package com.niteshkumar.tvremote.direct.proto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Pairing (polo) messages for the Android TV Remote v2 pairing protocol.
 * Field numbers are taken from polo.proto (see PROTOCOL.md). All message
 * building uses Proto only; no generated protobuf code is used.
 */
public final class PairingMessages {

    private PairingMessages() {
    }

    public static final int PROTOCOL_VERSION = 2;
    public static final int STATUS_OK = 200;
    public static final int STATUS_ERROR = 400;
    public static final int STATUS_BAD_CONFIGURATION = 401;
    public static final int STATUS_BAD_SECRET = 402;

    public static final String SERVICE_NAME = "atvremote";

    public static final int FIELD_PAIRING_REQUEST = 10;
    public static final int FIELD_PAIRING_REQUEST_ACK = 11;
    public static final int FIELD_OPTIONS = 20;
    public static final int FIELD_CONFIGURATION = 30;
    public static final int FIELD_CONFIGURATION_ACK = 31;
    public static final int FIELD_SECRET = 40;
    public static final int FIELD_SECRET_ACK = 41;

    public static final int ENCODING_HEXADECIMAL = 3;
    public static final int SYMBOL_LENGTH = 6;
    public static final int ROLE_INPUT = 1;

    /** Wraps one sub-message as an OuterMessage with version 2 / status OK. */
    static byte[] outer(int subField, byte[] subMessage) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Proto.writeVarintField(out, 1, PROTOCOL_VERSION);
        Proto.writeVarintField(out, 2, STATUS_OK);
        Proto.writeBytesField(out, subField, subMessage);
        return out.toByteArray();
    }

    /** PairingRequest: service_name field 1, client_name field 2. */
    public static byte[] pairingRequest(String clientName) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeStringField(inner, 1, SERVICE_NAME);
        Proto.writeStringField(inner, 2, clientName);
        return outer(FIELD_PAIRING_REQUEST, inner.toByteArray());
    }

    /** Encoding sub-message: type field 1, symbol_length field 2. */
    static byte[] encoding() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Proto.writeVarintField(out, 1, ENCODING_HEXADECIMAL);
        Proto.writeVarintField(out, 2, SYMBOL_LENGTH);
        return out.toByteArray();
    }

    /** Options: input_encodings field 1 (one hexadecimal encoding),
     * preferred_role field 3 = INPUT. */
    public static byte[] options() throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeBytesField(inner, 1, encoding());
        Proto.writeVarintField(inner, 3, ROLE_INPUT);
        return outer(FIELD_OPTIONS, inner.toByteArray());
    }

    /** Configuration: encoding field 1, client_role field 2 = INPUT. */
    public static byte[] configuration() throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeBytesField(inner, 1, encoding());
        Proto.writeVarintField(inner, 2, ROLE_INPUT);
        return outer(FIELD_CONFIGURATION, inner.toByteArray());
    }

    /** Secret: secret field 1 (32-byte digest). */
    public static byte[] secret(byte[] digest) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeBytesField(inner, 1, digest);
        return outer(FIELD_SECRET, inner.toByteArray());
    }

    /** A parsed OuterMessage. */
    public static final class Outer {
        public final int protocolVersion;
        public final int status;
        /** The one sub-message field number present, or -1 if none. */
        public final int subField;
        /** The raw bytes of that sub-message, or null. */
        public final byte[] subMessage;

        Outer(int protocolVersion, int status, int subField, byte[] subMessage) {
            this.protocolVersion = protocolVersion;
            this.status = status;
            this.subField = subField;
            this.subMessage = subMessage;
        }

        public boolean isOk() {
            return status == STATUS_OK;
        }

        public boolean has(int field) {
            return subField == field;
        }
    }

    /** Parses an OuterMessage; the first sub-message field wins. */
    public static Outer parseOuter(byte[] data) throws IOException {
        List<Proto.Field> fields = Proto.parse(data);
        int version = (int) Proto.varintValue(fields, 1, 0);
        int status = (int) Proto.varintValue(fields, 2, 0);
        for (Proto.Field f : fields) {
            if (f.number >= 10 && f.wireType == Proto.WIRE_LENGTH_DELIMITED) {
                return new Outer(version, status, f.number, f.bytes);
            }
        }
        return new Outer(version, status, -1, null);
    }

    /** server_name from a PairingRequestAck body (field 1, may be absent). */
    public static String parseServerName(byte[] ackBody) throws IOException {
        if (ackBody == null) {
            return null;
        }
        return Proto.stringValue(Proto.parse(ackBody), 1);
    }

    /** secret bytes from a SecretAck body (field 1, may be absent). */
    public static byte[] parseSecretAck(byte[] ackBody) throws IOException {
        if (ackBody == null) {
            return null;
        }
        Proto.Field f = Proto.first(Proto.parse(ackBody), 1);
        return f == null ? null : f.bytes;
    }
}
