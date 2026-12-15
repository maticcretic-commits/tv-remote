package com.niteshkumar.tvremote.direct.proto;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

/**
 * Reads varint-length-prefixed protobuf messages from a stream, coping
 * with messages split across reads and several messages in one read.
 * Returns null only on a clean EOF before any byte of the next message.
 * Throws IOException on a corrupt length prefix or a truncated message.
 */
public final class FramedReader {

    /** Largest single message accepted; the remote messages are tiny. */
    public static final int MAX_MESSAGE_BYTES = 1024 * 1024;

    private final InputStream in;

    public FramedReader(InputStream in) {
        this.in = in;
    }

    /** Reads one complete message, or null on clean EOF. */
    public byte[] readMessage() throws IOException {
        int first = in.read();
        if (first < 0) {
            return null;
        }
        long length = first & 0x7F;
        int shift = 7;
        int bytesRead = 1;
        while ((first & 0x80) != 0) {
            if (bytesRead >= 10) {
                throw new IOException("Corrupt length prefix: varint longer than 10 bytes");
            }
            int b = in.read();
            if (b < 0) {
                throw new EOFException("EOF inside length prefix");
            }
            length |= ((long) (b & 0x7F)) << shift;
            shift += 7;
            first = b;
            bytesRead++;
        }
        if (length < 0 || length > MAX_MESSAGE_BYTES) {
            throw new IOException("Message length out of range: " + length);
        }
        byte[] message = new byte[(int) length];
        int offset = 0;
        while (offset < message.length) {
            int n = in.read(message, offset, message.length - offset);
            if (n < 0) {
                throw new EOFException("EOF inside message body");
            }
            offset += n;
        }
        return message;
    }
}
