package com.niteshkumar.tvremote.direct.proto;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.interfaces.RSAPublicKey;

/**
 * Pairing secret and certificate fingerprint helpers.
 *
 * Secret (verified, see PROTOCOL.md): SHA-256 over, in order, the
 * minimal unsigned big-endian bytes of the client RSA modulus, client
 * RSA exponent, server RSA modulus, server RSA exponent, and the
 * 2-byte nonce decoded from the last 4 hex characters of the 6-char
 * TV code. The TV builds the displayed code as hex(digest[0]) + nonce,
 * so the first byte of the digest must match the first byte of the
 * entered code — checked locally before anything is sent.
 */
public final class SecretUtil {

    private SecretUtil() {
    }

    /** Validates a 6-character hexadecimal code; throws IllegalArgumentException. */
    public static void validateCode(String code) {
        if (code == null || code.length() != 6) {
            throw new IllegalArgumentException("Pairing code must be exactly 6 characters");
        }
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) {
                throw new IllegalArgumentException("Pairing code must be hexadecimal (0-9, A-F)");
            }
        }
    }

    /** Computes the 32-byte pairing secret for a validated code. */
    public static byte[] computeSecret(RSAPublicKey clientKey, RSAPublicKey serverKey, String code) {
        validateCode(code);
        byte[] nonce = hexDecode(code.substring(2, 6));
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(unsignedBytes(clientKey.getModulus()));
            digest.update(unsignedBytes(clientKey.getPublicExponent()));
            digest.update(unsignedBytes(serverKey.getModulus()));
            digest.update(unsignedBytes(serverKey.getPublicExponent()));
            digest.update(nonce);
            return digest.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Local check: does the entered code match the digest computed from
     * this code's nonce and the two certificates? True only when the
     * digest's first byte equals the code's first byte.
     */
    public static boolean codeMatches(RSAPublicKey clientKey, RSAPublicKey serverKey, String code) {
        byte[] digest = computeSecret(clientKey, serverKey, code);
        int firstByte = Integer.parseInt(code.substring(0, 2), 16);
        return (digest[0] & 0xFF) == firstByte;
    }

    /** Minimal unsigned big-endian bytes of a positive BigInteger. */
    static byte[] unsignedBytes(BigInteger value) {
        byte[] raw = value.toByteArray();
        int start = 0;
        while (start < raw.length - 1 && raw[start] == 0) {
            start++;
        }
        if (start == 0) {
            return raw;
        }
        byte[] out = new byte[raw.length - start];
        System.arraycopy(raw, start, out, 0, out.length);
        return out;
    }

    /** Decodes an even-length hex string to bytes. */
    static byte[] hexDecode(String hex) {
        int len = hex.length();
        byte[] out = new byte[len / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /** Lower-case hex of a byte array. */
    public static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    /** SHA-256 fingerprint (lower-case hex) of a certificate's DER encoding. */
    public static String certificateFingerprint(Certificate cert)
            throws CertificateEncodingException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return toHex(digest.digest(cert.getEncoded()));
    }
}
