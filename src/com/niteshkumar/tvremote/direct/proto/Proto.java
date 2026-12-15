package com.niteshkumar.tvremote.direct.proto;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal protobuf wire helpers, written from the protobuf wire-format
 * specification for this project. No protobuf runtime is used.
 *
 * Wire types used here: 0 = varint, 2 = length-delimited. Messages on
 * the TV remote sockets are length-delimited: a varint byte-length
 * prefix followed by the serialised message (see PROTOCOL.md).
 */
public final class Proto {

    private Proto() {
    }

    public static final int WIRE_VARINT = 0;
    public static final int WIRE_LENGTH_DELIMITED = 2;

    /** One parsed field of a message. */
    public static final class Field {
        public final int number;
        public final int wireType;
        /** Set when wireType == WIRE_VARINT. */
        public final long varint;
        /** Set when wireType == WIRE_LENGTH_DELIMITED. */
        public final byte[] bytes;

        Field(int number, int wireType, long varint, byte[] bytes) {
            this.number = number;
            this.wireType = wireType;
            this.varint = varint;
            this.bytes = bytes;
        }
    }

    /** Writes an unsigned varint (7 bits per byte, low groups first). */
    public static void writeVarint(OutputStream out, long value) throws IOException {
        long v = value;
        while (true) {
            if ((v & ~0x7FL) == 0) {
                out.write((int) v);
                return;
            }
            out.write((int) ((v & 0x7F) | 0x80));
            v >>>= 7;
        }
    }

    /** Reads one unsigned varint. Throws on EOF or a varint longer than 10 bytes. */
    public static long readVarint(InputStream in) throws IOException {
        long result = 0;
        int shift = 0;
        for (int i = 0; i < 10; i++) {
            int b = in.read();
            if (b < 0) {
                throw new EOFException("EOF while reading varint");
            }
            result |= ((long) (b & 0x7F)) << shift;
            if ((b & 0x80) == 0) {
                return result;
            }
            shift += 7;
        }
        throw new IOException("Varint longer than 10 bytes (corrupt length prefix)");
    }

    public static int tag(int fieldNumber, int wireType) {
        return (fieldNumber << 3) | wireType;
    }

    public static void writeTag(OutputStream out, int fieldNumber, int wireType) throws IOException {
        writeVarint(out, tag(fieldNumber, wireType));
    }

    public static void writeVarintField(OutputStream out, int fieldNumber, long value) throws IOException {
        writeTag(out, fieldNumber, WIRE_VARINT);
        writeVarint(out, value);
    }

    public static void writeBytesField(OutputStream out, int fieldNumber, byte[] value) throws IOException {
        writeTag(out, fieldNumber, WIRE_LENGTH_DELIMITED);
        writeVarint(out, value.length);
        out.write(value);
    }

    public static void writeStringField(OutputStream out, int fieldNumber, String value) throws IOException {
        writeBytesField(out, fieldNumber, value.getBytes("UTF-8"));
    }

    /** Parses a serialised message into its fields, in order. */
    public static List<Field> parse(byte[] data) throws IOException {
        List<Field> fields = new ArrayList<Field>();
        int pos = 0;
        while (pos < data.length) {
            long rawTag = readVarintFrom(data, pos);
            int tagLen = varintLength(data, pos);
            pos += tagLen;
            int fieldNumber = (int) (rawTag >>> 3);
            int wireType = (int) (rawTag & 0x7);
            if (fieldNumber <= 0) {
                throw new IOException("Invalid field number 0");
            }
            if (wireType == WIRE_VARINT) {
                long value = readVarintFrom(data, pos);
                pos += varintLength(data, pos);
                fields.add(new Field(fieldNumber, wireType, value, null));
            } else if (wireType == WIRE_LENGTH_DELIMITED) {
                long len = readVarintFrom(data, pos);
                pos += varintLength(data, pos);
                if (len < 0 || len > data.length - pos) {
                    throw new IOException("Length-delimited field overruns message");
                }
                byte[] bytes = new byte[(int) len];
                System.arraycopy(data, pos, bytes, 0, (int) len);
                pos += (int) len;
                fields.add(new Field(fieldNumber, wireType, 0, bytes));
            } else {
                throw new IOException("Unsupported wire type " + wireType);
            }
        }
        return fields;
    }

    /** Returns the first field with the given number, or null. */
    public static Field first(List<Field> fields, int number) {
        for (Field f : fields) {
            if (f.number == number) {
                return f;
            }
        }
        return null;
    }

    /** Returns the string value of the first length-delimited field, or null. */
    public static String stringValue(List<Field> fields, int number) throws IOException {
        Field f = first(fields, number);
        if (f == null || f.bytes == null) {
            return null;
        }
        return new String(f.bytes, "UTF-8");
    }

    /** Returns the varint value of the first varint field, or the default. */
    public static long varintValue(List<Field> fields, int number, long defaultValue) {
        Field f = first(fields, number);
        if (f == null || f.wireType != WIRE_VARINT) {
            return defaultValue;
        }
        return f.varint;
    }

    private static long readVarintFrom(byte[] data, int pos) throws IOException {
        long result = 0;
        int shift = 0;
        for (int i = 0; i < 10; i++) {
            if (pos + i >= data.length) {
                throw new EOFException("Truncated varint in message");
            }
            int b = data[pos + i] & 0xFF;
            result |= ((long) (b & 0x7F)) << shift;
            if ((b & 0x80) == 0) {
                return result;
            }
            shift += 7;
        }
        throw new IOException("Varint longer than 10 bytes in message");
    }

    private static int varintLength(byte[] data, int pos) throws IOException {
        for (int i = 0; i < 10; i++) {
            if (pos + i >= data.length) {
                throw new EOFException("Truncated varint in message");
            }
            if ((data[pos + i] & 0x80) == 0) {
                return i + 1;
            }
        }
        throw new IOException("Varint longer than 10 bytes in message");
    }

    /** Writes one framed message: varint length prefix + message bytes. */
    public static void writeFramed(OutputStream out, byte[] message) throws IOException {
        writeVarint(out, message.length);
        out.write(message);
        out.flush();
    }

    /** Builds the framed form of a message (length prefix + bytes). */
    public static byte[] framed(byte[] message) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeFramed(out, message);
        return out.toByteArray();
    }
}
