package com.niteshkumar.tvremote.direct;

import java.util.ArrayList;
import java.util.List;

/**
 * Tilt tab model (v2.0.8). Pure Java, desktop-tested.
 *
 * <p>Decides whether the Bluetooth host and the Wi-Fi host are
 * different TVs, and resolves the one-tap fix target: which Wi-Fi
 * profile the fix should switch to. The 7 Nov 2026 home test had
 * Wi-Fi on the Sony BRAVIA 2 II (192.168.1.2) while Bluetooth HID
 * was connected to "Bedroom TV" (the Mi TV Stick, 192.168.1.4) —
 * two different screens, and the mismatch warning sat buried in
 * Settings. The Tilt tab shows the warning prominently with one
 * tap that switches Wi-Fi to the Bluetooth TV.</p>
 *
 * <p>An address match means SAME TV even when the names differ
 * ("Bedroom TV" vs "Mi TV Stick" can be one stick with two names),
 * so a saved-address match never counts as a mismatch and never
 * offers a fix. A fix target is resolved by saved Bluetooth
 * address first, then by loose name match, then — when exactly one
 * other profile exists — by elimination: with two TVs, the
 * Bluetooth TV must be the other one. The button always names the
 * target TV, so the user sees what the tap will do before tapping;
 * when no profile can be identified there is no fix button, only
 * the instruction to save the address.</p>
 */
public final class TiltTabModel {

    private TiltTabModel() {
    }

    /** Minimal view of a TV profile — the activity adapts
     * {@code TvProfiles.Profile} to this. */
    public interface ProfileView {
        String id();

        String name();

        String ip();

        String bluetoothAddress();
    }

    /** A resolved fix target: which profile to switch to, and how
     * it was identified. */
    public static final class FixTarget {
        public final String profileId;
        public final String profileName;
        public final String profileIp;
        /** "address", "name", or "only-other". */
        public final String matchedBy;

        public FixTarget(String profileId, String profileName, String profileIp,
                         String matchedBy) {
            this.profileId = profileId;
            this.profileName = profileName;
            this.profileIp = profileIp;
            this.matchedBy = matchedBy;
        }
    }

    /** True when the Bluetooth TV and the Wi-Fi TV are clearly
     * different TVs: both names known and clearly different, and
     * the connected Bluetooth address is NOT the one saved on the
     * active profile. No Bluetooth connection, no active profile,
     * or an address match all mean "no mismatch". */
    public static boolean isMismatch(String btName, String btAddress, ProfileView active) {
        if (active == null) {
            return false;
        }
        String btAddr = BluetoothAddress.normalize(btAddress);
        if (btAddr.isEmpty()) {
            return false;
        }
        String savedAddr = BluetoothAddress.normalize(active.bluetoothAddress());
        if (!savedAddr.isEmpty() && savedAddr.equals(btAddr)) {
            return false;
        }
        return BtHostMismatch.namesClearlyDifferent(btName, active.name());
    }

    /** Resolves the profile the one-tap fix should switch to, or
     * null when no profile can be identified. Never returns the
     * active profile itself. */
    public static FixTarget resolveFixTarget(String btName, String btAddress,
                                             String activeId, List<ProfileView> profiles) {
        if (profiles == null) {
            return null;
        }
        String btAddr = BluetoothAddress.normalize(btAddress);
        // 1. Saved Bluetooth address match on a non-active profile.
        if (!btAddr.isEmpty()) {
            for (ProfileView profile : profiles) {
                if (profile == null || isActive(profile, activeId)) {
                    continue;
                }
                if (btAddr.equals(BluetoothAddress.normalize(profile.bluetoothAddress()))) {
                    return new FixTarget(profile.id(), profile.name(), profile.ip(), "address");
                }
            }
        }
        // 2. Loose name match on a non-active profile.
        String btNorm = BtHostMismatch.normalizeName(btName);
        if (!btNorm.isEmpty()) {
            for (ProfileView profile : profiles) {
                if (profile == null || isActive(profile, activeId)) {
                    continue;
                }
                String profileNorm = BtHostMismatch.normalizeName(profile.name());
                if (profileNorm.isEmpty()) {
                    continue;
                }
                if (btNorm.contains(profileNorm) || profileNorm.contains(btNorm)) {
                    return new FixTarget(profile.id(), profile.name(), profile.ip(), "name");
                }
            }
        }
        // 3. Elimination: exactly one other profile exists.
        List<ProfileView> others = new ArrayList<ProfileView>();
        for (ProfileView profile : profiles) {
            if (profile != null && !isActive(profile, activeId)) {
                others.add(profile);
            }
        }
        if (others.size() == 1) {
            ProfileView only = others.get(0);
            return new FixTarget(only.id(), only.name(), only.ip(), "only-other");
        }
        return null;
    }

    /** Button label for a resolved target — it names the TV and its
     * address, so the fix is explicit before the tap. */
    public static String fixButtonLabel(FixTarget target) {
        return "Switch Wi-Fi to " + target.profileName + " (" + target.profileIp + ")";
    }

    private static boolean isActive(ProfileView profile, String activeId) {
        return activeId != null && activeId.equals(profile.id());
    }
}
