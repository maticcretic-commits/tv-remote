package com.niteshkumar.tvremote.direct;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

/**
 * The phone's ADB identity (v2.1.0, Mirror tab).
 *
 * <p>ADB over TCP needs the client to prove itself: the TV's adbd
 * sends a 20-byte token, the client signs it with its RSA private
 * key, and the first time the key is unknown the TV shows an
 * "Allow USB debugging?" prompt for the key's fingerprint. One
 * key per phone — the laptop bridge's authorisation does NOT
 * transfer, so this key needs its own on-TV Allow tap.</p>
 *
 * <p>Pure Java (java.io + java.security only), so it is
 * desktop-tested. The private key is PKCS#8 DER in
 * {@code <dir>/adbkey}; the public key is base64 of the X.509
 * SubjectPublicKeyInfo DER in {@code <dir>/adbkey.pub} — the
 * same format adb itself uses (the .pub line is
 * {@code <base64> unknown@tvremote}). The key is generated once
 * on first use and never regenerated: regenerating would make
 * the TV ask again and would orphan the stored authorisation.</p>
 *
 * <p>Base64 here is a tiny hand-rolled standard-alphabet
 * implementation: java.util.Base64 needs API 26 and the app's
 * minSdk is 24, and android.util.Base64 is not available to the
 * desktop tests.</p>
 */
public final class AdbKeyStore {

    public static final String PRIVATE_NAME = "adbkey";
    public static final String PUBLIC_NAME = "adbkey.pub";
    /** Comment carried on the .pub line (adb format). */
    public static final String KEY_COMMENT = "unknown@tvremote";

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final char[] B64_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    private final File dir;
    private KeyPair pair;

    public AdbKeyStore(File dir) {
        this.dir = dir;
    }

    /** Loads the stored key pair, generating a fresh 2048-bit RSA
     * pair (and writing both files) when none exists yet. */
    public synchronized KeyPair loadOrGenerate() throws IOException, GeneralSecurityException {
        if (pair != null) {
            return pair;
        }
        File privFile = new File(dir, PRIVATE_NAME);
        File pubFile = new File(dir, PUBLIC_NAME);
        if (privFile.exists() && pubFile.exists()) {
            byte[] privDer = readAll(privFile);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            PrivateKey priv = kf.generatePrivate(new PKCS8EncodedKeySpec(privDer));
            String pubLine = new String(readAll(pubFile), UTF8).trim();
            String b64 = pubLine.split(" ", 2)[0];
            PublicKey pub = kf.generatePublic(new X509EncodedKeySpec(base64Decode(b64)));
            pair = new KeyPair(pub, priv);
            return pair;
        }
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        pair = gen.generateKeyPair();
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create ADB key directory: " + dir);
        }
        writeAll(privFile, pair.getPrivate().getEncoded());
        String pubLine = base64Encode(pair.getPublic().getEncoded()) + " " + KEY_COMMENT;
        writeAll(pubFile, pubLine.getBytes(UTF8));
        return pair;
    }

    /** The public-key string sent in an AUTH type-2 reply: base64
     * of the SubjectPublicKeyInfo DER plus the comment, NUL
     * terminated (adb sends the C string with its terminator). */
    public synchronized byte[] publicKeyAuthBytes() throws IOException, GeneralSecurityException {
        KeyPair kp = loadOrGenerate();
        String line = base64Encode(kp.getPublic().getEncoded()) + " " + KEY_COMMENT;
        byte[] raw = line.getBytes(UTF8);
        byte[] out = new byte[raw.length + 1];
        System.arraycopy(raw, 0, out, 0, raw.length);
        out[raw.length] = 0;
        return out;
    }

    /** Signs the adbd AUTH token. adb signs with SHA-1
     * (PKCS#1 v1.5) — the Android 9 stick's adbd expects exactly
     * that; a SHA-256 signature is rejected. */
    public synchronized byte[] signToken(byte[] token) throws IOException, GeneralSecurityException {
        KeyPair kp = loadOrGenerate();
        Signature sig = Signature.getInstance("SHA1withRSA");
        sig.initSign(kp.getPrivate());
        sig.update(token);
        return sig.sign();
    }

    /** SHA-256 fingerprint of the public key, for display on the
     * "check the TV" prompt (the TV shows the key fingerprint). */
    public synchronized String publicKeyFingerprint() throws IOException, GeneralSecurityException {
        KeyPair kp = loadOrGenerate();
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(kp.getPublic().getEncoded());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < digest.length; i++) {
                if (i > 0) {
                    sb.append(':');
                }
                sb.append(String.format("%02X", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new GeneralSecurityException("SHA-256 unavailable", e);
        }
    }

    private static byte[] readAll(File file) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static void writeAll(File file, byte[] bytes) throws IOException {
        FileOutputStream out = new FileOutputStream(file);
        try {
            out.write(bytes);
        } finally {
            out.close();
        }
    }

    /** Standard-alphabet Base64, with padding. Public so the
     * desktop tests can check it. */
    public static String base64Encode(byte[] data) {
        StringBuilder sb = new StringBuilder(((data.length + 2) / 3) * 4);
        for (int i = 0; i < data.length; i += 3) {
            int b0 = data[i] & 0xFF;
            int b1 = i + 1 < data.length ? data[i + 1] & 0xFF : 0;
            int b2 = i + 2 < data.length ? data[i + 2] & 0xFF : 0;
            sb.append(B64_ALPHABET[(b0 >> 2) & 0x3F]);
            sb.append(B64_ALPHABET[((b0 << 4) | (b1 >> 4)) & 0x3F]);
            sb.append(i + 1 < data.length ? B64_ALPHABET[((b1 << 2) | (b2 >> 6)) & 0x3F] : '=');
            sb.append(i + 2 < data.length ? B64_ALPHABET[b2 & 0x3F] : '=');
        }
        return sb.toString();
    }

    /** Standard-alphabet Base64 decode (ignores whitespace).
     * Public so the desktop tests can check it. */
    public static byte[] base64Decode(String text) {
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '+' || c == '/' || c == '=') {
                clean.append(c);
            }
        }
        String s = clean.toString();
        if (s.length() % 4 != 0) {
            throw new IllegalArgumentException("Bad Base64 length");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i += 4) {
            int v0 = b64Value(s.charAt(i));
            int v1 = b64Value(s.charAt(i + 1));
            int v2 = s.charAt(i + 2) == '=' ? 0 : b64Value(s.charAt(i + 2));
            int v3 = s.charAt(i + 3) == '=' ? 0 : b64Value(s.charAt(i + 3));
            out.write((v0 << 2) | (v1 >> 4));
            if (s.charAt(i + 2) != '=') {
                out.write(((v1 << 4) | (v2 >> 2)) & 0xFF);
            }
            if (s.charAt(i + 3) != '=') {
                out.write(((v2 << 6) | v3) & 0xFF);
            }
        }
        return out.toByteArray();
    }

    private static int b64Value(char c) {
        if (c >= 'A' && c <= 'Z') {
            return c - 'A';
        }
        if (c >= 'a' && c <= 'z') {
            return c - 'a' + 26;
        }
        if (c >= '0' && c <= '9') {
            return c - '0' + 52;
        }
        if (c == '+') {
            return 62;
        }
        if (c == '/') {
            return 63;
        }
        throw new IllegalArgumentException("Bad Base64 character: " + c);
    }
}
