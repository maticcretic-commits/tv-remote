package com.niteshkumar.tvremote.direct;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Builds a self-signed X.509 v3 certificate for a software RSA keypair,
 * with hand-written ASN.1/DER encoding — no BouncyCastle, no generated
 * code, no Android classes. This file is platform-free on purpose: the
 * desktop-JVM test suite compiles and exercises this exact source.
 *
 * Why a software certificate exists at all: v1.0.0 kept the client
 * keypair in AndroidKeyStore with a PKCS#1-only, SHA-256-only key.
 * Under TLS 1.3 the CertificateVerify signature for RSA keys uses
 * RSA-PSS, which such a restricted hardware key cannot produce, and
 * the TV handshake failed inside Conscrypt's RSA routines. The fix
 * (see PROTOCOL.md) forces TLS 1.2 and presents a certificate for a
 * software key, which the default provider can sign with
 * SHA256withRSA. The certificate is a device identity, not a user
 * secret: the pairing that binds it to a TV is the on-TV code plus
 * the pinned server fingerprint, unchanged.
 *
 * Encoding kept deliberately minimal and correct: version 3, a
 * random 64-bit serial, SHA256withRSA signature, issuer == subject
 * (single CN attribute), UTCTime validity, subjectPublicKeyInfo for
 * the RSA key, and one extension — BasicConstraints CA:false.
 * The result must parse with CertificateFactory and its
 * self-signature must verify with its own public key (both are
 * asserted by the desktop tests).
 */
public final class SelfSignedCert {

    private static final int[] OID_SHA256_WITH_RSA = {1, 2, 840, 113549, 1, 1, 11};
    private static final int[] OID_RSA_ENCRYPTION = {1, 2, 840, 113549, 1, 1, 1};
    private static final int[] OID_COMMON_NAME = {2, 5, 4, 3};
    private static final int[] OID_BASIC_CONSTRAINTS = {2, 5, 29, 19};

    private SelfSignedCert() {
    }

    /** Generates a certificate valid from now for 10 years, with a random 64-bit serial. */
    public static X509Certificate generate(KeyPair keyPair, String commonName) throws Exception {
        Calendar start = Calendar.getInstance();
        Calendar end = Calendar.getInstance();
        end.add(Calendar.YEAR, 10);
        BigInteger serial;
        SecureRandom random = new SecureRandom();
        do {
            // BigInteger(numBits, Random) is always >= 0; loop only to exclude 0.
            serial = new BigInteger(64, random);
        } while (serial.signum() == 0);
        return generate(keyPair, commonName, start.getTime(), end.getTime(), serial);
    }

    /** Generates a certificate for the given validity window and serial number. */
    public static X509Certificate generate(KeyPair keyPair, String commonName,
                                           Date notBefore, Date notAfter, BigInteger serial)
            throws Exception {
        if (!(keyPair.getPublic() instanceof RSAPublicKey)) {
            throw new IllegalArgumentException("Self-signed certificate requires an RSA keypair");
        }
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
        PrivateKey privateKey = keyPair.getPrivate();
        byte[] tbs = buildTbs(publicKey, commonName, notBefore, notAfter, serial);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(tbs);
        byte[] signature = signer.sign();
        byte[] certDer = sequence(tbs, algorithmIdentifier(), bitString(signature));
        CertificateFactory factory = CertificateFactory.getInstance("X509");
        X509Certificate cert = (X509Certificate) factory.generateCertificate(
                new ByteArrayInputStream(certDer));
        // The certificate presented on the TLS connection and the public
        // key used by the pairing-secret hash must be the same keypair:
        // CertStore takes both from the single PKCS#12 entry holding
        // this certificate and its private key. Assert the builder
        // itself kept that invariant (defence in depth; the desktop
        // tests assert it again with an independently generated key).
        if (!cert.getPublicKey().equals(publicKey)) {
            throw new IllegalStateException("Generated certificate does not carry the given public key");
        }
        return cert;
    }

    /** DER encoding of the TBSCertificate structure. Package-visible for testing. */
    static byte[] buildTbs(RSAPublicKey publicKey, String commonName,
                           Date notBefore, Date notAfter, BigInteger serial) throws IOException {
        byte[] version = new byte[]{(byte) 0xA0, 0x03, 0x02, 0x01, 0x02}; // [0] EXPLICIT INTEGER 2
        byte[] name = distinguishedName(commonName);
        byte[] validity = sequence(utcTime(notBefore), utcTime(notAfter));
        byte[] spki = subjectPublicKeyInfo(publicKey);
        byte[] extensions = explicitTag(3, sequence(basicConstraintsExtension()));
        return sequence(version, integer(serial), algorithmIdentifier(),
                name, validity, name, spki, extensions);
    }

    private static byte[] distinguishedName(String commonName) throws IOException {
        // RDNSequence: SEQUENCE { SET { SEQUENCE { OID CN, UTF8String } } }
        byte[] atv = sequence(oid(OID_COMMON_NAME), utf8String(commonName));
        return sequence(set(atv));
    }

    private static byte[] subjectPublicKeyInfo(RSAPublicKey publicKey) throws IOException {
        byte[] rsaKey = sequence(integer(publicKey.getModulus()), integer(publicKey.getPublicExponent()));
        return sequence(algorithmIdentifier(OID_RSA_ENCRYPTION), bitString(rsaKey));
    }

    private static byte[] basicConstraintsExtension() throws IOException {
        // Extension: SEQUENCE { OID 2.5.29.19, OCTET STRING { SEQUENCE {} } }
        // An empty BasicConstraints SEQUENCE means cA = false (the default).
        return sequence(oid(OID_BASIC_CONSTRAINTS), octetString(sequence()));
    }

    private static byte[] algorithmIdentifier() throws IOException {
        return algorithmIdentifier(OID_SHA256_WITH_RSA);
    }

    private static byte[] algorithmIdentifier(int[] oid) throws IOException {
        return sequence(oid(oid), nullValue());
    }

    // ------------------------------------------------------------------
    // Minimal DER primitives (all original code).
    // ------------------------------------------------------------------

    private static byte[] sequence(byte[]... parts) throws IOException {
        return tlv(0x30, concat(parts));
    }

    private static byte[] set(byte[]... parts) throws IOException {
        return tlv(0x31, concat(parts));
    }

    private static byte[] explicitTag(int tagNo, byte[] content) throws IOException {
        return tlv(0xA0 + tagNo, content);
    }

    private static byte[] integer(BigInteger value) throws IOException {
        if (value.signum() < 0) {
            throw new IllegalArgumentException("DER INTEGER must not be negative here");
        }
        return tlv(0x02, value.toByteArray());
    }

    private static byte[] oid(int[] arcs) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(40 * arcs[0] + arcs[1]);
        for (int i = 2; i < arcs.length; i++) {
            writeBase128(body, arcs[i]);
        }
        return tlv(0x06, body.toByteArray());
    }

    private static void writeBase128(ByteArrayOutputStream out, int value) {
        // Base-128, most-significant group first, continuation bit on all but the last.
        int[] groups = new int[5];
        int count = 0;
        do {
            groups[count++] = value & 0x7F;
            value >>>= 7;
        } while (value != 0);
        for (int i = count - 1; i >= 0; i--) {
            out.write(groups[i] | (i == 0 ? 0 : 0x80));
        }
    }

    private static byte[] utf8String(String value) throws IOException {
        return tlv(0x0C, value.getBytes("UTF-8"));
    }

    private static byte[] utcTime(Date date) throws IOException {
        SimpleDateFormat format = new SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return tlv(0x17, format.format(date).getBytes("US-ASCII"));
    }

    private static byte[] octetString(byte[] content) throws IOException {
        return tlv(0x04, content);
    }

    private static byte[] bitString(byte[] content) throws IOException {
        byte[] withUnusedBits = new byte[content.length + 1];
        withUnusedBits[0] = 0; // 0 unused bits in the final byte
        System.arraycopy(content, 0, withUnusedBits, 1, content.length);
        return tlv(0x03, withUnusedBits);
    }

    private static byte[] nullValue() {
        return new byte[]{0x05, 0x00};
    }

    private static byte[] tlv(int tag, byte[] content) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(tag);
        writeLength(out, content.length);
        out.write(content);
        return out.toByteArray();
    }

    private static void writeLength(ByteArrayOutputStream out, int length) throws IOException {
        if (length < 128) {
            out.write(length);
            return;
        }
        byte[] bytes = BigInteger.valueOf(length).toByteArray();
        int start = 0;
        while (start < bytes.length - 1 && bytes[start] == 0) {
            start++;
        }
        int count = bytes.length - start;
        out.write(0x80 | count);
        out.write(bytes, start, count);
    }

    private static byte[] concat(byte[]... parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.write(part);
        }
        return out.toByteArray();
    }
}
