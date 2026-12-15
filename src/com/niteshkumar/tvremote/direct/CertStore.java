package com.niteshkumar.tvremote.direct;

import android.content.Context;
import android.content.SharedPreferences;

import com.niteshkumar.tvremote.direct.proto.SecretUtil;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;

import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * Client identity and pairing state.
 *
 * Client identity (v1.0.1): a SOFTWARE RSA-2048 keypair and a
 * self-signed certificate (see SelfSignedCert) stored in an
 * app-private PKCS#12 file under getFilesDir(). v1.0.0 kept the
 * keypair in AndroidKeyStore with a PKCS#1-only, SHA-256-only key;
 * the TV handshake then failed inside Conscrypt's RSA routines
 * (TLS 1.3 CertificateVerify needs RSA-PSS, which that key could
 * not produce). The software key has no such restriction, and both
 * TLS contexts now force TLS 1.2 (see PROTOCOL.md).
 *
 * The PKCS#12 file password below is INTERNAL OBFUSCATION, not a
 * security boundary: the file lives in the app-private directory,
 * anyone with device/root access can read both the file and this
 * password from the app, and that is accepted. The pairing
 * certificate is a device identity, not a user secret. What binds
 * this identity to a TV is the on-TV pairing code plus the pinned
 * server fingerprint — both unchanged. Do not treat the password
 * below as a credential and do not rotate it as if it were one;
 * changing it would orphan every stored identity file.
 *
 * Invariant (required by PROTOCOL.md): the certificate presented
 * on the TLS connection and the public key used by the pairing
 * secret hash come from the SAME PKCS#12 entry, so the hash always
 * uses the presented certificate's key. clientPublicKey() reads
 * the public key out of the same certificate keyManagers() presents.
 *
 * Pairing state and settings live in private SharedPreferences.
 * No credentials leave the device.
 */
public final class CertStore implements RemoteClient.SslIdentity {

    /** Alias of the client identity entry, in the PKCS#12 file (v1.0.1) and, for cleanup only, the old AndroidKeyStore entry (v1.0.0). */
    static final String KEY_ALIAS = "tvremote-direct-client";
    private static final String PREFS = "tv_remote_direct";
    private static final String IDENTITY_FILE = "client-identity.p12";

    /**
     * Internal obfuscation password for the app-private PKCS#12 file.
     * NOT a secret and NOT a security boundary — see the class
     * comment. It must stay constant across app updates, or stored
     * identity files can no longer be opened.
     */
    private static final char[] STORE_PASSWORD = "tv-remote-direct-identity-v1".toCharArray();

    private static final String KEY_PINNED = "pinned_server_sha256";
    private static final String KEY_PAIRED = "paired";
    private static final String KEY_IP = "last_ip";
    private static final String KEY_PROFILES = "tv_profiles_v1";
    private static final String KEY_BACK_FIRST = "back_first_enabled";
    private static final String KEY_PAIR_PORT = "pairing_port";
    private static final String KEY_CMD_PORT = "command_port";
    private static final String KEY_CLIENT_NAME = "client_name";
    private static final String KEY_LAUNCH_DELAY = "launch_delay_ms";
    private static final String KEY_DIGIT_GAP = "digit_gap_ms";
    private static final String KEY_APP_LINK = "app_link";
    private static final String KEY_PLAYER = "player";
    private static final String KEY_LIST_SOURCE = "channel_list_source";
    private static final String KEY_IMPORTED_CHANNELS = "imported_channels";
    private static final String KEY_PLAYLIST_URL = "playlist_url";
    private static final String KEY_NUMBERING_MAP = "nummap_v1_";
    private static final String KEY_NUMBERING_UNDO = "nummap_undo_v1_";
    private static final String KEY_VOICE_LANG = "voice_lang";
    private static final String KEY_NUVIO_CONFIGURED = "nuvio_configured";

    /** Player choices. The app-link value is the player's package
     * name, used as the launch value in the app-link message. Only
     * the public package-name strings are used; no player code is
     * included in this app. OwnTV's package name was verified from
     * its public repository (tv.own.owntv). */
    public static final String PLAYER_TIVIMATE = "tivimate";
    public static final String PLAYER_OWNTV = "owntv";
    public static final String TIVIMATE_LINK = "ar.tvplayer.tv";
    public static final String OWNTV_LINK = "tv.own.owntv";

    /** Built-in channel-list sources. "india" is the v1.4.0 default. */
    public static final String LIST_INDIA = "india";
    public static final String LIST_CURATED = "curated";
    public static final String LIST_IMPORTED = "imported";

    private final Context context;

    public CertStore(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences prefs() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------------
    // Client keypair / certificate (software key, app-private PKCS#12)
    // ------------------------------------------------------------------

    private File identityFile() {
        return new File(context.getFilesDir(), IDENTITY_FILE);
    }

    /**
     * Loads the identity store, generating a fresh software keypair +
     * self-signed certificate on first use (or if the stored file is
     * missing or unusable). Synchronised so two threads cannot
     * generate competing identities.
     */
    private synchronized KeyStore identityStore() throws Exception {
        File file = identityFile();
        KeyStore ks = KeyStore.getInstance("PKCS12");
        if (file.exists()) {
            try {
                FileInputStream in = new FileInputStream(file);
                try {
                    ks.load(in, STORE_PASSWORD);
                } finally {
                    in.close();
                }
                if (ks.isKeyEntry(KEY_ALIAS)) {
                    Certificate cert = ks.getCertificate(KEY_ALIAS);
                    if (cert instanceof X509Certificate
                            && cert.getPublicKey() instanceof RSAPublicKey) {
                        return ks;
                    }
                }
                // Stored file is unusable (wrong entry / wrong key type):
                // fall through and generate a fresh identity.
            } catch (Exception e) {
                // Corrupt or unreadable file: fall through and regenerate.
                // The old file is overwritten below.
            }
        }
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048, new SecureRandom());
        KeyPair keyPair = generator.generateKeyPair();
        X509Certificate cert = SelfSignedCert.generate(keyPair, "TV Remote Direct");
        ks.load(null, STORE_PASSWORD);
        ks.setKeyEntry(KEY_ALIAS, keyPair.getPrivate(), STORE_PASSWORD,
                new Certificate[]{cert});
        // Write via a temp file + rename so a crash mid-write cannot
        // leave a half-written identity file behind.
        File tmp = new File(context.getFilesDir(), IDENTITY_FILE + ".tmp");
        FileOutputStream out = new FileOutputStream(tmp);
        try {
            ks.store(out, STORE_PASSWORD);
        } finally {
            out.close();
        }
        if (!tmp.renameTo(file)) {
            // Fallback: rename failed (e.g. target exists on some
            // filesystems) — write directly over the old file.
            FileOutputStream direct = new FileOutputStream(file);
            try {
                ks.store(direct, STORE_PASSWORD);
            } finally {
                direct.close();
            }
            tmp.delete();
        }
        return ks;
    }

    /** Returns the client certificate, generating the identity on first use. */
    public X509Certificate clientCertificate() throws Exception {
        Certificate cert = identityStore().getCertificate(KEY_ALIAS);
        if (!(cert instanceof X509Certificate)) {
            throw new IllegalStateException("Client certificate missing");
        }
        return (X509Certificate) cert;
    }

    // DIAG BUILD ONLY (1.3.0-diag): accessors for the androidLib pairing
    // engine, which loads the same PKCS#12 identity file itself. The
    // password accessor returns a copy; the password remains internal
    // obfuscation, not a secret (see the class comment).
    /** The app-private PKCS#12 identity file. */
    public File identityStoreFile() {
        return identityFile();
    }

    /** A copy of the PKCS#12 store password. */
    public static char[] identityStorePassword() {
        return STORE_PASSWORD.clone();
    }

    @Override
    public RSAPublicKey clientPublicKey() throws Exception {
        // Same certificate the TLS contexts present (same store entry),
        // so the pairing-secret hash uses the presented key. See the
        // class comment and SelfSignedCert's own invariant check.
        return (RSAPublicKey) clientCertificate().getPublicKey();
    }

    private KeyManager[] keyManagers() throws Exception {
        KeyStore ks = identityStore();
        KeyManagerFactory factory = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        factory.init(ks, STORE_PASSWORD);
        return factory.getKeyManagers();
    }

    // ------------------------------------------------------------------
    // TLS contexts (TLS 1.2 only — see PROTOCOL.md)
    // ------------------------------------------------------------------

    @Override
    public SSLContext pairingContext() throws Exception {
        SSLContext ssl = SSLContext.getInstance("TLSv1.2");
        ssl.init(keyManagers(), new TrustManager[]{acceptAllTrustManager()}, new SecureRandom());
        return ssl;
    }

    @Override
    public SSLContext commandContext(final String pinnedFingerprint) throws Exception {
        if (pinnedFingerprint == null || pinnedFingerprint.isEmpty()) {
            throw new IllegalStateException("No pinned TV certificate — pair first");
        }
        SSLContext ssl = SSLContext.getInstance("TLSv1.2");
        ssl.init(keyManagers(), new TrustManager[]{pinningTrustManager(pinnedFingerprint)}, new SecureRandom());
        return ssl;
    }

    /** Pairing only: accepts the server certificate so it can be captured and bound by the TV code. */
    private static X509TrustManager acceptAllTrustManager() {
        return new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        };
    }

    /** Command connections: only the certificate pinned at pairing is trusted. */
    private static X509TrustManager pinningTrustManager(final String pinnedFingerprint) {
        return new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                if (chain == null || chain.length == 0) {
                    throw new CertificateException("TV sent no certificate");
                }
                try {
                    String fingerprint = SecretUtil.certificateFingerprint(chain[0]);
                    if (!fingerprint.equalsIgnoreCase(pinnedFingerprint)) {
                        throw new CertificateException(
                                "TV certificate does not match the one pinned at pairing. Pair again.");
                    }
                } catch (CertificateException e) {
                    throw e;
                } catch (Exception e) {
                    throw new CertificateException("Could not check TV certificate: " + e.getMessage(), e);
                }
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        };
    }

    // ------------------------------------------------------------------
    // TV profiles (v1.6.0, S4): shared client identity + one pinned
    // fingerprint per profile. The PKCS#12 identity file above is
    // NEVER regenerated on upgrade or profile switch; losing it
    // would require re-pairing every TV. Legacy single-TV prefs
    // are migrated once into the first profile ("TV 1") and kept
    // in sync as a fallback, so v1.5.1 pairings survive the
    // upgrade with no re-pairing.
    // ------------------------------------------------------------------

    private TvProfiles cachedProfiles;
    private boolean profilesLoaded;

    private synchronized void ensureProfilesLoaded() {
        if (profilesLoaded) {
            return;
        }
        profilesLoaded = true;
        String encoded = prefs().getString(KEY_PROFILES, "");
        if (encoded != null && !encoded.isEmpty()) {
            cachedProfiles = TvProfiles.decode(encoded);
            return;
        }
        // First v1.6.0 run: migrate the v1.5.1 single-TV state.
        // The legacy keys stay in place as a fallback. Ports are
        // read directly here (not via pairingPort()/commandPort(),
        // which re-enter this loader while the cache is null).
        String legacyIp = prefs().getString(KEY_IP, "");
        String legacyPin = prefs().getString(KEY_PINNED, "");
        boolean legacyPaired = prefs().getBoolean(KEY_PAIRED, false);
        int legacyPairPort = prefs().getInt(KEY_PAIR_PORT, 6467);
        int legacyCmdPort = prefs().getInt(KEY_CMD_PORT, 6466);
        cachedProfiles = TvProfiles.migrateLegacy(legacyIp, legacyPairPort, legacyCmdPort,
                legacyPin, legacyPaired);
        if (cachedProfiles.count() > 0) {
            prefs().edit().putString(KEY_PROFILES, cachedProfiles.encode()).apply();
        }
    }

    private void saveProfiles() {
        if (cachedProfiles != null) {
            prefs().edit().putString(KEY_PROFILES, cachedProfiles.encode()).apply();
        }
    }

    /** All saved TV profiles (migrating the legacy state first). */
    public TvProfiles profiles() {
        ensureProfilesLoaded();
        return cachedProfiles;
    }

    /** The active profile, or null when no TV has been added yet. */
    public TvProfiles.Profile activeProfile() {
        ensureProfilesLoaded();
        return cachedProfiles.active();
    }

    public boolean setActiveProfile(String id) {
        ensureProfilesLoaded();
        if (!cachedProfiles.setActive(id)) {
            return false;
        }
        saveProfiles();
        // Keep the legacy fallback keys pointing at the active TV
        // so any code reading them sees the active TV.
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null) {
            prefs().edit()
                    .putString(KEY_IP, active.ip)
                    .putInt(KEY_PAIR_PORT, active.pairingPort)
                    .putInt(KEY_CMD_PORT, active.commandPort)
                    .putString(KEY_PINNED, active.fingerprint)
                    .putBoolean(KEY_PAIRED, active.paired)
                    .apply();
        }
        return true;
    }

    /** Adds an unpaired profile (next "TV N" name) and makes it
     * active. The caller fills in the address before pairing. */
    public TvProfiles.Profile addProfile(String ip, int pairingPort, int commandPort) {
        ensureProfilesLoaded();
        TvProfiles.Profile added = cachedProfiles.add(cachedProfiles.nextName(), ip,
                pairingPort, commandPort);
        saveProfiles();
        return added;
    }

    /** Forgets ONE profile's pairing only. The shared client
     * identity file is KEPT (other TVs keep working), and the
     * profile record itself is removed. This replaces the v1.5.1
     * behaviour of deleting the identity file, which would have
     * orphaned every TV. */
    public void forgetProfile(String id) {
        ensureProfilesLoaded();
        cachedProfiles.remove(id);
        saveProfiles();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null) {
            prefs().edit()
                    .putString(KEY_IP, active.ip)
                    .putInt(KEY_PAIR_PORT, active.pairingPort)
                    .putInt(KEY_CMD_PORT, active.commandPort)
                    .putString(KEY_PINNED, active.fingerprint)
                    .putBoolean(KEY_PAIRED, active.paired)
                    .apply();
        } else {
            prefs().edit().remove(KEY_PINNED).putBoolean(KEY_PAIRED, false).apply();
        }
    }

    /** Forgets the ACTIVE profile's pairing only (see
     * {@link #forgetProfile}). Kept under the old name for the
     * single call site; it no longer deletes the identity. */
    public void forgetTv() throws Exception {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null) {
            forgetProfile(active.id);
        } else {
            prefs().edit().remove(KEY_PINNED).putBoolean(KEY_PAIRED, false).apply();
        }
    }

    /** Back-first gated experiment (S1): default ON. */
    public boolean backFirstEnabled() {
        return prefs().getBoolean(KEY_BACK_FIRST, true);
    }

    public void setBackFirstEnabled(boolean enabled) {
        prefs().edit().putBoolean(KEY_BACK_FIRST, enabled).apply();
    }

    // ------------------------------------------------------------------
    // Pairing state + settings (delegating to the active profile)
    // ------------------------------------------------------------------

    public void storePairing(String fingerprint) {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active == null) {
            active = cachedProfiles.add(cachedProfiles.nextName(),
                    prefs().getString(KEY_IP, ""), pairingPort(), commandPort());
        }
        cachedProfiles.replace(active.withFingerprint(fingerprint, true));
        saveProfiles();
        prefs().edit().putString(KEY_PINNED, fingerprint).putBoolean(KEY_PAIRED, true).apply();
    }

    public boolean isPaired() {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null) {
            return active.paired;
        }
        return prefs().getBoolean(KEY_PAIRED, false);
    }

    public String pinnedFingerprint() {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null && !active.fingerprint.isEmpty()) {
            return active.fingerprint;
        }
        return prefs().getString(KEY_PINNED, "");
    }

    public String lastIp() {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null && !active.ip.isEmpty()) {
            return active.ip;
        }
        return prefs().getString(KEY_IP, "");
    }

    public void setLastIp(String ip) {
        prefs().edit().putString(KEY_IP, ip).apply();
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null && !active.ip.equals(ip)) {
            cachedProfiles.replace(active.withAddress(ip, active.pairingPort, active.commandPort));
            saveProfiles();
        }
    }

    public int pairingPort() {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null) {
            return active.pairingPort;
        }
        return prefs().getInt(KEY_PAIR_PORT, 6467);
    }

    public int commandPort() {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null) {
            return active.commandPort;
        }
        return prefs().getInt(KEY_CMD_PORT, 6466);
    }

    public void setPorts(int pairingPort, int commandPort) {
        prefs().edit().putInt(KEY_PAIR_PORT, pairingPort).putInt(KEY_CMD_PORT, commandPort).apply();
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null
                && (active.pairingPort != pairingPort || active.commandPort != commandPort)) {
            cachedProfiles.replace(active.withAddress(active.ip, pairingPort, commandPort));
            saveProfiles();
        }
    }

    public String clientName() {
        return prefs().getString(KEY_CLIENT_NAME, "My TV Remote");
    }

    public void setClientName(String name) {
        prefs().edit().putString(KEY_CLIENT_NAME, name).apply();
    }

    public long launchDelayMs() {
        return prefs().getLong(KEY_LAUNCH_DELAY, 2500L);
    }

    public long digitGapMs() {
        return prefs().getLong(KEY_DIGIT_GAP, 200L);
    }

    public void setTimings(long launchDelayMs, long digitGapMs) {
        prefs().edit().putLong(KEY_LAUNCH_DELAY, launchDelayMs).putLong(KEY_DIGIT_GAP, digitGapMs).apply();
    }

    public String appLink() {
        return prefs().getString(KEY_APP_LINK, TIVIMATE_LINK);
    }

    public void setAppLink(String appLink) {
        prefs().edit().putString(KEY_APP_LINK, appLink).apply();
    }

    /** Selected player ("tivimate" by default). */
    public String player() {
        String stored = prefs().getString(KEY_PLAYER, PLAYER_TIVIMATE);
        return PLAYER_OWNTV.equals(stored) ? PLAYER_OWNTV : PLAYER_TIVIMATE;
    }

    public void setPlayer(String player) {
        prefs().edit().putString(KEY_PLAYER,
                PLAYER_OWNTV.equals(player) ? PLAYER_OWNTV : PLAYER_TIVIMATE).apply();
    }

    /** Launch value for the selected player (its package name). */
    public String playerAppLink() {
        return PLAYER_OWNTV.equals(player()) ? OWNTV_LINK : TIVIMATE_LINK;
    }

    // ------------------------------------------------------------------
    // App-shortcut slots (v1.4.2): per-slot editable launch link and
    // package identifier, keyed by the slot id in ShortcutSlots.
    // Defaults come from ShortcutSlots; an empty stored value means
    // "use the default", except CocoFlix/OwnTV whose defaults are
    // empty on purpose (unverified / launch-off). A stored value of
    // a single space is never used; clearing a field restores the
    // slot default for link slots, and empties package slots.
    // ------------------------------------------------------------------

    public String shortcutLink(String slotId, String defaultLink) {
        String stored = prefs().getString("slot_link_" + slotId, null);
        return stored == null ? defaultLink : stored;
    }

    public void setShortcutLink(String slotId, String link) {
        prefs().edit().putString("slot_link_" + slotId, link == null ? "" : link).apply();
    }

    public String shortcutPackage(String slotId, String defaultPackage) {
        String stored = prefs().getString("slot_pkg_" + slotId, null);
        return stored == null ? defaultPackage : stored;
    }

    public void setShortcutPackage(String slotId, String pkg) {
        prefs().edit().putString("slot_pkg_" + slotId, pkg == null ? "" : pkg).apply();
    }

    /**
     * OwnTV launch (v1.4.2): OFF by default. The bare-package launch
     * value tv.own.owntv was REJECTED on Nitesh's stick (30 Oct 2026:
     * connection reset, TV back at Home, nothing open), so OwnTV
     * channel taps skip the app-link launch unless the user turns
     * this on and supplies a launch value that works on their TV.
     * When off, the plain-words copy says to open OwnTV by hand
     * first, then tap channels (digits + OK, full-screen only).
     */
    public boolean owntvLaunchEnabled() {
        return prefs().getBoolean("owntv_launch_enabled", false);
    }

    public void setOwntvLaunchEnabled(boolean enabled) {
        prefs().edit().putBoolean("owntv_launch_enabled", enabled).apply();
    }

    /** OwnTV launch value when its launch is enabled. Default is the
     * unproven intent: candidate from ShortcutSlots (v2.1.7; the
     * market:// form was replaced 13 Nov 2026 after the stick
     * routed it to Aptoide) — editable, never presented as
     * working until a home test proves it. */
    public String owntvLaunchValue() {
        return prefs().getString("owntv_launch_value",
                ShortcutSlots.OWNTV_LAUNCH_CANDIDATE);
    }

    public void setOwntvLaunchValue(String value) {
        prefs().edit().putString("owntv_launch_value", value == null ? "" : value).apply();
    }

    // ------------------------------------------------------------------
    // v2.1.7 launch-value migration (one-time, 13 Nov 2026).
    // Stored per-slot links override the new defaults, so without
    // this a phone that had saved the OLD defaults would keep the
    // market:// OwnTV value (Aptoide retry screen) and the
    // Netflix /title link forever. Only a stored value still
    // equal to its OLD default is replaced; anything the user
    // typed themselves (a stored value that differs from the old
    // default) is left alone. Nothing stored at all needs no
    // migration — the new default applies. The flag is set even
    // when nothing needed replacing, so this runs once.
    // ------------------------------------------------------------------

    /** Old OwnTV launch default (v1.6.0–v2.1.6), replaced in v2.1.7. */
    public static final String OWNTV_LAUNCH_VALUE_V216 = "market://launch?id=tv.own.owntv";

    /** Old Netflix link default (v1.2.0–v2.1.6), replaced in v2.1.7. */
    public static final String NETFLIX_LINK_V216 = "https://www.netflix.com/title";

    public void migrateLaunchValuesV217() {
        if (prefs().getBoolean("launch_values_migrated_v217", false)) {
            return;
        }
        SharedPreferences.Editor editor = prefs().edit();
        String owntv = prefs().getString("owntv_launch_value", null);
        if (OWNTV_LAUNCH_VALUE_V216.equals(owntv)) {
            editor.putString("owntv_launch_value",
                    ShortcutSlots.OWNTV_LAUNCH_CANDIDATE);
        }
        String netflix = prefs().getString("slot_link_" + ShortcutSlots.NETFLIX, null);
        if (NETFLIX_LINK_V216.equals(netflix)) {
            editor.putString("slot_link_" + ShortcutSlots.NETFLIX,
                    ShortcutSlots.find(ShortcutSlots.NETFLIX).defaultLink);
        }
        editor.putBoolean("launch_values_migrated_v217", true);
        editor.apply();
    }

    /** Whether a channel tap opens the player first (app-link
     * launch) before sending digits — stored PER PLAYER (v1.5.0
     * audit fix). BOTH players default OFF in v1.6.0 (S11): the
     * 31 Oct 2026 live session showed EVERY channel tap resetting
     * the connection and reconnecting, with the launch-first step
     * the prime suspect, and OFF + hand-open + digits-only is the
     * proven working pattern. The toggle remains, and a one-tap
     * "Open player now" button stays available. An explicitly
     * stored value (the user turned it on) is always respected —
     * only the default for a never-touched setting changed. */
    public boolean openPlayerBeforeSwitch(String player) {
        if (PLAYER_OWNTV.equals(player)) {
            return prefs().getBoolean("open_before_switch_owntv", false);
        }
        return prefs().getBoolean("open_before_switch_tivimate", false);
    }

    public void setOpenPlayerBeforeSwitch(String player, boolean value) {
        if (PLAYER_OWNTV.equals(player)) {
            prefs().edit().putBoolean("open_before_switch_owntv", value).apply();
        } else {
            prefs().edit().putBoolean("open_before_switch_tivimate", value).apply();
        }
    }

    public String playerDisplayName() {
        return PLAYER_OWNTV.equals(player()) ? "OwnTV" : "TiviMate";
    }

    /** Built-in/imported channel-list source; "india" by default. */
    public String listSource() {
        String stored = prefs().getString(KEY_LIST_SOURCE, LIST_INDIA);
        if (LIST_CURATED.equals(stored) || LIST_IMPORTED.equals(stored)) {
            return stored;
        }
        return LIST_INDIA;
    }

    public void setListSource(String source) {
        if (!LIST_CURATED.equals(source) && !LIST_IMPORTED.equals(source)) {
            source = LIST_INDIA;
        }
        prefs().edit().putString(KEY_LIST_SOURCE, source).apply();
    }

    /** Imported playlist in channels.txt format (U+001F fields), or "". */
    public String importedChannelsText() {
        return prefs().getString(KEY_IMPORTED_CHANNELS, "");
    }

    public String playlistUrl() {
        return prefs().getString(KEY_PLAYLIST_URL, "");
    }

    public void setImportedChannels(String channelsText, String playlistUrl) {
        prefs().edit()
                .putString(KEY_IMPORTED_CHANNELS, channelsText == null ? "" : channelsText)
                .putString(KEY_PLAYLIST_URL, playlistUrl == null ? "" : playlistUrl)
                .putString(KEY_LIST_SOURCE, LIST_IMPORTED)
                .apply();
    }

    /** Clears an imported playlist; the caller picks the next source. */
    public void clearImportedChannels() {
        prefs().edit().remove(KEY_IMPORTED_CHANNELS).remove(KEY_PLAYLIST_URL).apply();
    }

    public boolean hasImportedChannels() {
        String text = importedChannelsText();
        return text != null && !text.trim().isEmpty();
    }

    // Channel number overrides, keyed by tvg-id (or "n<number>" fallback).

    public int numberOverride(String key, int fallback) {
        return prefs().getInt("num_" + key, fallback);
    }

    public void setNumberOverride(String key, int number) {
        prefs().edit().putInt("num_" + key, number).apply();
    }

    public void clearNumberOverride(String key) {
        prefs().edit().remove("num_" + key).apply();
    }

    public boolean hasNumberOverride(String key) {
        return prefs().contains("num_" + key);
    }

    // ------------------------------------------------------------------
    // Per-profile channel numbering (v1.7.0, S1): the numbering
    // layer lives on the TV profile, never global. Stored under a
    // separate key per profile so the 9-field profile encoding in
    // TvProfiles is untouched (changing it would drop every saved
    // profile on upgrade). The undo snapshot holds the previous
    // imported layer only; manual overrides survive an undo.
    // ------------------------------------------------------------------

    private static String profileMapId(String profileId) {
        return profileId == null || profileId.isEmpty() ? "none" : profileId;
    }

    public NumberingMap numberingMapFor(String profileId) {
        String encoded = prefs().getString(KEY_NUMBERING_MAP + profileMapId(profileId), "");
        return NumberingMap.decode(encoded);
    }

    public void saveNumberingMap(String profileId, NumberingMap map) {
        prefs().edit().putString(KEY_NUMBERING_MAP + profileMapId(profileId),
                map == null ? "" : map.encode()).apply();
    }

    public String numberingUndoFor(String profileId) {
        return prefs().getString(KEY_NUMBERING_UNDO + profileMapId(profileId), "");
    }

    public void saveNumberingUndo(String profileId, String encodedImportedLayer) {
        prefs().edit().putString(KEY_NUMBERING_UNDO + profileMapId(profileId),
                encodedImportedLayer == null ? "" : encodedImportedLayer).apply();
    }

    public void clearNumberingUndo(String profileId) {
        prefs().edit().remove(KEY_NUMBERING_UNDO + profileMapId(profileId)).apply();
    }

    /** Updates ONE profile's address (fingerprint + paired flag
     * preserved — an IP change is not a re-pair). Legacy fallback
     * keys follow when the profile is active. */
    public void updateProfileAddress(String profileId, String ip) {
        ensureProfilesLoaded();
        TvProfiles.Profile profile = cachedProfiles.find(profileId);
        if (profile == null || ip == null || ip.isEmpty()) {
            return;
        }
        cachedProfiles.replace(profile.withAddress(ip, profile.pairingPort, profile.commandPort));
        saveProfiles();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active != null && active.id.equals(profileId)) {
            prefs().edit().putString(KEY_IP, ip).apply();
        }
    }

    /** v1.8.0: records the mDNS instance name a TV announces
     * (e.g. "Living room TV") on ONE profile. Fingerprint,
     * pairing flag and address are untouched — linking a name
     * is not a re-pair. A blank name clears nothing: it is
     * ignored, so a stored name is never wiped by a bad call. */
    public void updateProfileServiceName(String profileId, String serviceName) {
        ensureProfilesLoaded();
        TvProfiles.Profile profile = cachedProfiles.find(profileId);
        if (profile == null || serviceName == null || serviceName.trim().isEmpty()) {
            return;
        }
        cachedProfiles.replace(profile.withServiceName(serviceName.trim()));
        saveProfiles();
    }

    /** v2.0.8: saves a Bluetooth address on ANY profile (not just
     * the active one), for the Tilt tab's one-tap host-mismatch
     * fix: after switching Wi-Fi to the Bluetooth TV, the address
     * is saved on that profile so the next HID connect auto-switches
     * instead of warning. Same rules as setActiveBluetoothAddress:
     * an empty value clears, an invalid value saves nothing and
     * returns false, an unknown profile returns false. */
    public boolean setProfileBluetoothAddress(String profileId, String bluetoothAddress) {
        ensureProfilesLoaded();
        TvProfiles.Profile profile = cachedProfiles.find(profileId);
        if (profile == null) {
            return false;
        }
        String value = bluetoothAddress == null ? "" : bluetoothAddress.trim();
        if (!value.isEmpty() && !BluetoothAddress.isValid(value)) {
            return false;
        }
        cachedProfiles.replace(profile.withBluetoothAddress(value));
        saveProfiles();
        return true;
    }

    /** v2.0.3: saves the ACTIVE profile's Bluetooth address
     * (typed in by the owner in Settings). Returns true when
     * saved. An empty value clears the stored address (the app
     * goes back to waiting for the TV to connect). An invalid
     * value returns false and saves NOTHING — the old value is
     * kept, and the caller says so in plain words. No active
     * profile also returns false. */
    public boolean setActiveBluetoothAddress(String bluetoothAddress) {
        ensureProfilesLoaded();
        TvProfiles.Profile active = cachedProfiles.active();
        if (active == null) {
            return false;
        }
        String value = bluetoothAddress == null ? "" : bluetoothAddress.trim();
        if (!value.isEmpty() && !BluetoothAddress.isValid(value)) {
            return false;
        }
        cachedProfiles.replace(active.withBluetoothAddress(value));
        saveProfiles();
        return true;
    }

    /** v1.8.0: adds an unpaired profile for a TV found by mDNS
     * discovery, with its announced name recorded so later
     * launches can find it by name again. The profile's display
     * name is the TV's own announced name. Makes it active, like
     * addProfile. The caller still pairs with the TV's code. */
    public TvProfiles.Profile addDiscoveredProfile(String name, String serviceName,
                                                   String ip, int pairingPort, int commandPort) {
        ensureProfilesLoaded();
        String safeName = name == null || name.trim().isEmpty() ? cachedProfiles.nextName()
                : name.trim();
        TvProfiles.Profile added = cachedProfiles.addWithServiceName(safeName, serviceName,
                ip, pairingPort, commandPort);
        saveProfiles();
        return added;
    }

    // ------------------------------------------------------------------
    // Voice v1 (v1.7.0, S3): recognition language + the Nuvio
    // confirmation. Nuvio stays hidden until Nitesh confirms it is
    // configured on the stick; nothing here probes the stick.
    // ------------------------------------------------------------------

    /** Speech-recognition language: "en-IN" default, "hi-IN" only
     * other value. Anything else stored reads back as en-IN. */
    public String voiceLanguage() {
        String stored = prefs().getString(KEY_VOICE_LANG, "en-IN");
        return "hi-IN".equals(stored) ? "hi-IN" : "en-IN";
    }

    public void setVoiceLanguage(String language) {
        prefs().edit().putString(KEY_VOICE_LANG,
                "hi-IN".equals(language) ? "hi-IN" : "en-IN").apply();
    }

    public boolean nuvioConfigured() {
        return prefs().getBoolean(KEY_NUVIO_CONFIGURED, false);
    }

    public void setNuvioConfigured(boolean configured) {
        prefs().edit().putBoolean(KEY_NUVIO_CONFIGURED, configured).apply();
    }

    // Favourites and recents (v1.1.0, DESIGN.md). Ordered lists of
    // channel override keys, stored as one U+001F-joined string in the
    // same SharedPreferences as the number overrides. Favourites keep
    // the order starred; recents keep most-recent-first, capped at 5.

    private static final String KEY_FAVOURITES = "favourites";
    private static final String KEY_RECENTS = "recents";
    private static final int MAX_RECENTS = 5;

    private java.util.List<String> loadKeyList(String prefKey) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        String stored = prefs().getString(prefKey, "");
        if (stored == null || stored.isEmpty()) {
            return out;
        }
        for (String part : stored.split("\u001f", -1)) {
            if (!part.isEmpty() && !out.contains(part)) {
                out.add(part);
            }
        }
        return out;
    }

    private void saveKeyList(String prefKey, java.util.List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) {
                sb.append('\u001f');
            }
            sb.append(keys.get(i));
        }
        prefs().edit().putString(prefKey, sb.toString()).apply();
    }

    public java.util.List<String> favourites() {
        return loadKeyList(KEY_FAVOURITES);
    }

    public boolean isFavourite(String key) {
        return favourites().contains(key);
    }

    public void setFavourite(String key, boolean favourite) {
        java.util.List<String> keys = favourites();
        if (favourite) {
            if (!keys.contains(key)) {
                keys.add(key);
            }
        } else {
            keys.remove(key);
        }
        saveKeyList(KEY_FAVOURITES, keys);
    }

    public java.util.List<String> recents() {
        return loadKeyList(KEY_RECENTS);
    }

    public void recordRecent(String key) {
        java.util.List<String> keys = recents();
        keys.remove(key);
        keys.add(0, key);
        while (keys.size() > MAX_RECENTS) {
            keys.remove(keys.size() - 1);
        }
        saveKeyList(KEY_RECENTS, keys);
    }

    // Channels filter persistence (v2.1.8). The selected language
    // and genre on the Channels screen survive a relaunch; an
    // unknown stored value reads back as "All", never a dead
    // filter. Favourites / Recent stay a transient view and are
    // not persisted — the screen opens on the persisted language
    // and genre with the full list.
    private static final String KEY_CHANNEL_LANGUAGE = "channel_language_filter";
    private static final String KEY_CHANNEL_GENRE = "channel_genre_filter";

    public String channelLanguageFilter() {
        String stored = prefs().getString(KEY_CHANNEL_LANGUAGE,
                ChannelFilters.LANGUAGE_ALL);
        return ChannelFilters.isLanguage(stored)
                ? stored : ChannelFilters.LANGUAGE_ALL;
    }

    public void setChannelLanguageFilter(String language) {
        prefs().edit().putString(KEY_CHANNEL_LANGUAGE,
                ChannelFilters.isLanguage(language)
                        ? language : ChannelFilters.LANGUAGE_ALL).apply();
    }

    public String channelGenreFilter() {
        String stored = prefs().getString(KEY_CHANNEL_GENRE,
                ChannelFilters.GENRE_ALL);
        return ChannelFilters.isGenre(stored)
                ? stored : ChannelFilters.GENRE_ALL;
    }

    public void setChannelGenreFilter(String genre) {
        prefs().edit().putString(KEY_CHANNEL_GENRE,
                ChannelFilters.isGenre(genre)
                        ? genre : ChannelFilters.GENRE_ALL).apply();
    }
}
