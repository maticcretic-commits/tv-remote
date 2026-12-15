package com.niteshkumar.tvremote.direct.proto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Remote (command) messages for the Android TV Remote v2 protocol.
 * Field numbers are taken from remotemessage.proto (see PROTOCOL.md).
 */
public final class RemoteMessages {

    private RemoteMessages() {
    }

    public static final int FIELD_CONFIGURE = 1;
    public static final int FIELD_SET_ACTIVE = 2;
    public static final int FIELD_ERROR = 3;
    public static final int FIELD_PING_REQUEST = 8;
    public static final int FIELD_PING_RESPONSE = 9;
    public static final int FIELD_KEY_INJECT = 10;
    /** RemoteImeKeyInject: carries RemoteAppInfo while a TV text field
     * is focused (v1.4.2). Field numbers from remotemessage.proto. */
    public static final int FIELD_IME = 20;
    /** RemoteImeBatchEdit: the client-to-TV text message (v1.4.2).
     * Field numbers from remotemessage.proto: ime_counter = 1,
     * field_counter = 2, edit_info = 3 (repeated, per the louis49
     * PR #46 description — the published .proto shows a single
     * edit_info, which cannot carry a whole string). */
    public static final int FIELD_BATCH_EDIT = 21;
    /** RemoteImeShowRequest: the TV asking the client to show its
     * keyboard UI (v1.4.2). Carries a RemoteTextFieldStatus in
     * field 2. Handled as an IME report, like field 20. */
    public static final int FIELD_IME_SHOW = 22;
    /** RemoteVoiceBegin (v1.9.0): session_id = 1, package_name = 2.
     * RemoteVoicePayload (v1.9.0): session_id = 1, samples = 2
     * (16-bit PCM, 8 kHz, mono, split into 20 KB messages — the
     * comment on RemoteVoicePayload in remotemessage.proto, re-fetched
     * 6 Nov 2026). RemoteVoiceEnd: session_id = 1. Field numbers
     * 30/31/32 are the RemoteMessage fields for these sub-messages. */
    public static final int FIELD_VOICE_BEGIN = 30;
    public static final int FIELD_VOICE_PAYLOAD = 31;
    public static final int FIELD_VOICE_END = 32;
    public static final int FIELD_START = 40;
    /** RemoteSetVolumeLevel (v1.4.2): volume_max/level/muted. This is
     * the "unhandled field 50" seen in home logs before v1.4.2. */
    public static final int FIELD_SET_VOLUME_LEVEL = 50;
    public static final int FIELD_APP_LINK = 90;

    /** Feature bits (see PROTOCOL.md). */
    public static final int FEATURE_PING = 1;
    public static final int FEATURE_KEY = 2;
    public static final int FEATURE_IME = 4;
    public static final int FEATURE_VOICE = 8;
    public static final int FEATURE_POWER = 32;
    public static final int FEATURE_VOLUME = 64;
    public static final int FEATURE_APP_LINK = 512;

    /** Features this app implements and requests. IME is REQUESTED
     * from v1.4.2: v1.4.1 excluded it (611), told the TV "no
     * keyboard input", and then sent letter key presses that the TV
     * ignores outside an IME session — so Type-on-TV did nothing
     * even with a text field focused (home test, 30 Oct 2026).
     * Requesting IME is what makes the TV send field-20/22 reports
     * and accept keyboard input (Home Assistant "Enable IME" option;
     * androidtvremote2 Feature.IME = 2^2). Voice is REQUESTED from
     * v1.9.0 (623): the voice message shapes are verified from
     * remotemessage.proto (see voiceBegin/voicePayload/voiceEnd) and
     * the phone now streams real mic audio; the STT-to-text path
     * stays as the fallback. */
    public static final int WANTED_FEATURES =
            FEATURE_PING | FEATURE_KEY | FEATURE_IME | FEATURE_VOICE | FEATURE_POWER | FEATURE_VOLUME | FEATURE_APP_LINK;

    public static final int DIRECTION_SHORT = 3;

    // RemoteKeyCode values (from remotemessage.proto, matching Android KeyEvent).
    public static final int KEY_HOME = 3;
    public static final int KEY_BACK = 4;
    public static final int KEY_0 = 7;
    public static final int KEY_1 = 8;
    public static final int KEY_2 = 9;
    public static final int KEY_3 = 10;
    public static final int KEY_4 = 11;
    public static final int KEY_5 = 12;
    public static final int KEY_6 = 13;
    public static final int KEY_7 = 14;
    public static final int KEY_8 = 15;
    public static final int KEY_9 = 16;
    public static final int KEY_DPAD_UP = 19;
    public static final int KEY_DPAD_DOWN = 20;
    public static final int KEY_DPAD_LEFT = 21;
    public static final int KEY_DPAD_RIGHT = 22;
    public static final int KEY_DPAD_CENTER = 23;
    public static final int KEY_VOLUME_UP = 24;
    public static final int KEY_VOLUME_DOWN = 25;
    public static final int KEY_ENTER = 66;
    /** Power key (Android KEYCODE_POWER = 26; RemoteKeyCode in
     * remotemessage.proto). v1.9.0: routines wake/sleep the TV with
     * this key inject. Wake works from standby only — a fully-off
     * TV cannot hear the network at all, and the UI says so. */
    public static final int KEY_POWER = 26;
    public static final int KEY_VOLUME_MUTE = 164;
    /** Delete key (Android KEYCODE_DEL = 67). Used only by the Remote
     * screen's Clear key (v1.1.0 design); the key-inject framing is
     * unchanged — this is just another key code in the same message. */
    public static final int KEY_DEL = 67;

    // Further key codes (RemoteKeyCode values, matching Android KeyEvent;
    // verified against the generated enum in the MIT-licensed androidLib
    // reference, read as a specification only — no code copied).
    // Added in v1.2.0 for the playback / menu / channel rows (and,
    // before v1.4.2, for Type-on-TV key-press typing — removed as
    // the text path; letter key presses do not type on this
    // protocol). All are sent with the same verified
    // SHORT key-inject message as every other key.
    public static final int KEY_MENU = 82;
    public static final int KEY_MEDIA_PLAY_PAUSE = 85;
    public static final int KEY_MEDIA_NEXT = 87;
    public static final int KEY_MEDIA_PREVIOUS = 88;
    public static final int KEY_MEDIA_REWIND = 89;
    public static final int KEY_MEDIA_FAST_FORWARD = 90;
    public static final int KEY_CHANNEL_UP = 166;
    public static final int KEY_CHANNEL_DOWN = 167;
    public static final int KEY_SPACE = 62;
    public static final int KEY_COMMA = 55;
    public static final int KEY_PERIOD = 56;
    public static final int KEY_MINUS = 69;
    public static final int KEY_APOSTROPHE = 75;
    public static final int KEY_AT = 77;
    public static final int KEY_SLASH = 76;
    /** First letter key code: KEYCODE_A = 29, letters run A..Z = 29..54. */
    public static final int KEY_A = 29;

    /** Key code for one character, or -1 if unsupported.
     * RETAINED for key-code mapping reference only. It is NOT the
     * text path: letter/special key presses sent as RemoteKeyInject
     * do nothing on this protocol (Home Assistant forum + maintainer
     * reply, and the v1.4.1 home test) — text goes through the IME
     * batch-edit path (see batchEdit) from v1.4.2. Letters are
     * lower-cased by the caller; only ASCII letters, digits, space
     * and a small punctuation set map. Anything else is -1. */
    public static int textKeyCode(char c) {
        if (c >= 'a' && c <= 'z') {
            return KEY_A + (c - 'a');
        }
        int digit = digitKeyCode(c);
        if (digit >= 0) {
            return digit;
        }
        switch (c) {
            case ' ': return KEY_SPACE;
            case ',': return KEY_COMMA;
            case '.': return KEY_PERIOD;
            case '-': return KEY_MINUS;
            case '\'': return KEY_APOSTROPHE;
            case '@': return KEY_AT;
            case '/': return KEY_SLASH;
            default: return -1;
        }
    }

    /** Returns the key code for a digit character, or -1. */
    public static int digitKeyCode(char digit) {
        switch (digit) {
            case '0': return KEY_0;
            case '1': return KEY_1;
            case '2': return KEY_2;
            case '3': return KEY_3;
            case '4': return KEY_4;
            case '5': return KEY_5;
            case '6': return KEY_6;
            case '7': return KEY_7;
            case '8': return KEY_8;
            case '9': return KEY_9;
            default: return -1;
        }
    }

    /**
     * RemoteConfigure: code1 field 1, device_info field 2.
     * DeviceInfo carries the FULL field set both open references send
     * in their configure reply (see PROTOCOL.md item 12):
     * model (1), vendor (2), unknown1 = 1 (3), unknown2 = "1" (4),
     * package_name (5), app_version (6). Earlier builds sent only
     * package_name + app_version; the TV may require the unknown
     * fields, which both the MIT androidLib reference (with model /
     * vendor) and the Apache-2.0 androidtvremote2 reference (without
     * model / vendor) include. Values are the caller's honest device
     * values; unknown1/unknown2 are the protocol constants.
     */
    public static byte[] configure(int code1, String model, String vendor,
                                   String packageName, String appVersion) throws IOException {
        ByteArrayOutputStream deviceInfo = new ByteArrayOutputStream();
        Proto.writeStringField(deviceInfo, 1, model == null ? "" : model);
        Proto.writeStringField(deviceInfo, 2, vendor == null ? "" : vendor);
        Proto.writeVarintField(deviceInfo, 3, 1);
        Proto.writeStringField(deviceInfo, 4, "1");
        Proto.writeStringField(deviceInfo, 5, packageName);
        Proto.writeStringField(deviceInfo, 6, appVersion);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Proto.writeVarintField(out, 1, code1);
        Proto.writeBytesField(out, 2, deviceInfo.toByteArray());
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_CONFIGURE, out.toByteArray());
        return msg.toByteArray();
    }

    /** RemoteSetActive: active field 1. */
    public static byte[] setActive(int active) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, active);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_SET_ACTIVE, inner.toByteArray());
        return msg.toByteArray();
    }

    /** RemotePingResponse: val1 field 1 (echo of the request value). */
    public static byte[] pingResponse(int val1) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, val1);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_PING_RESPONSE, inner.toByteArray());
        return msg.toByteArray();
    }

    /** RemoteKeyInject: key_code field 1, direction field 2 = SHORT. */
    public static byte[] keyInject(int keyCode) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, keyCode);
        Proto.writeVarintField(inner, 2, DIRECTION_SHORT);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_KEY_INJECT, inner.toByteArray());
        return msg.toByteArray();
    }

    /** RemoteAppLinkLaunchRequest: app_link field 1. */
    public static byte[] appLink(String appLink) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeStringField(inner, 1, appLink);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_APP_LINK, inner.toByteArray());
        return msg.toByteArray();
    }

    /** RemoteVoiceBegin (v1.9.0): session_id field 1, package_name
     * field 2. The session id is client-chosen; this app numbers
     * voice sessions 1, 2, 3… in one process (see VoiceFraming).
     * The .proto does not state what the TV does with the id, and
     * no fetched source shows a required value — 1-up counting is
     * the honest choice, not a verified TV behaviour. package_name
     * is the .proto's own note: "sent from the Android device as a
     * response to sending KEYCODE_SEARCH and not required when
     * sending audio" — so callers pass "" (empty) and the field is
     * still written, exactly as the message defines it. */
    public static byte[] voiceBegin(int sessionId, String packageName) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, sessionId);
        Proto.writeStringField(inner, 2, packageName == null ? "" : packageName);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_VOICE_BEGIN, inner.toByteArray());
        return msg.toByteArray();
    }

    /** RemoteVoicePayload (v1.9.0): session_id field 1, samples
     * field 2 — 16-bit PCM, 8 kHz, mono. Callers must keep each
     * samples payload at or under VoiceFraming.MAX_PAYLOAD_BYTES
     * (20 KB, the .proto comment's split size). */
    public static byte[] voicePayload(int sessionId, byte[] samples, int offset, int length)
            throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, sessionId);
        byte[] chunk = new byte[length];
        System.arraycopy(samples, offset, chunk, 0, length);
        Proto.writeBytesField(inner, 2, chunk);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_VOICE_PAYLOAD, inner.toByteArray());
        return msg.toByteArray();
    }

    /** RemoteVoiceEnd (v1.9.0): session_id field 1. */
    public static byte[] voiceEnd(int sessionId) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, sessionId);
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_VOICE_END, inner.toByteArray());
        return msg.toByteArray();
    }

    /** A parsed RemoteMessage: the one sub-message field present, or -1. */
    public static final class Parsed {
        public final int field;
        public final byte[] body;

        Parsed(int field, byte[] body) {
            this.field = field;
            this.body = body;
        }
    }

    public static Parsed parse(byte[] data) throws IOException {
        List<Proto.Field> fields = Proto.parse(data);
        for (Proto.Field f : fields) {
            if (f.wireType == Proto.WIRE_LENGTH_DELIMITED) {
                return new Parsed(f.number, f.bytes);
            }
        }
        return new Parsed(-1, null);
    }

    /** code1 from a RemoteConfigure body (field 1, default 0). */
    public static int parseConfigureCode1(byte[] body) throws IOException {
        if (body == null) {
            return 0;
        }
        return (int) Proto.varintValue(Proto.parse(body), 1, 0);
    }

    /** model/vendor/package/app_version/unknown1/unknown2 from a RemoteConfigure device_info. */
    public static String[] parseDeviceInfo(byte[] body) throws IOException {
        String[] info = new String[] {"", "", "", "", "", ""}; // model, vendor, package, version, unknown1, unknown2
        if (body == null) {
            return info;
        }
        Proto.Field deviceInfo = Proto.first(Proto.parse(body), 2);
        if (deviceInfo == null || deviceInfo.bytes == null) {
            return info;
        }
        List<Proto.Field> df = Proto.parse(deviceInfo.bytes);
        info[0] = orEmpty(Proto.stringValue(df, 1));
        info[1] = orEmpty(Proto.stringValue(df, 2));
        info[2] = orEmpty(Proto.stringValue(df, 5));
        info[3] = orEmpty(Proto.stringValue(df, 6));
        info[4] = String.valueOf(Proto.varintValue(df, 3, 0));
        info[5] = orEmpty(Proto.stringValue(df, 4));
        return info;
    }

    public static int parseSetActive(byte[] body) throws IOException {
        if (body == null) {
            return 0;
        }
        return (int) Proto.varintValue(Proto.parse(body), 1, 0);
    }

    public static int parsePingVal(byte[] body) throws IOException {
        if (body == null) {
            return 0;
        }
        return (int) Proto.varintValue(Proto.parse(body), 1, 0);
    }

    public static boolean parseStarted(byte[] body) throws IOException {
        if (body == null) {
            return false;
        }
        return Proto.varintValue(Proto.parse(body), 1, 0) != 0;
    }

    /** A parsed RemoteSetVolumeLevel, or null when the body does not
     * carry a sane level. Inner field numbers (remotemessage.proto,
     * via the generated bindings read 30 Oct 2026): volume_max = 6,
     * volume_level = 7, volume_muted = 8; player_model = 3 is a
     * length-delimited field and is ignored here. The sanity guard
     * (max &gt; 0, 0 &le; level &le; max) means a mis-numbered body can
     * never show an invented volume level in the UI. */
    public static final class VolumeLevel {
        public final int max;
        public final int level;
        public final boolean muted;

        VolumeLevel(int max, int level, boolean muted) {
            this.max = max;
            this.level = level;
            this.muted = muted;
        }
    }

    public static VolumeLevel parseVolumeLevel(byte[] body) throws IOException {
        if (body == null) {
            return null;
        }
        List<Proto.Field> fields = Proto.parse(body);
        long max = Proto.varintValue(fields, 6, -1);
        long level = Proto.varintValue(fields, 7, -1);
        if (max <= 0 || level < 0 || level > max) {
            return null;
        }
        boolean muted = Proto.varintValue(fields, 8, 0) != 0;
        return new VolumeLevel((int) max, (int) level, muted);
    }

    /** RemoteAppInfo from a RemoteImeKeyInject body (field 20), or
     * null when no app is reported. Returns {app_package, label}:
     * app_info is field 1 of the outer body; inside it, label is
     * field 10 and app_package is field 12. This is the ONLY
     * protocol report of the foreground app, and it arrives only
     * while a TV text field is focused — the UI must never present
     * it as a general "now playing" state. */
    public static String[] parseImeAppInfo(byte[] body) throws IOException {
        ImeStatus status = parseImeStatus(body);
        if (status == null) {
            return null;
        }
        return new String[]{status.appPackage, status.appLabel};
    }

    /** Full IME session state from a field-20 (RemoteImeKeyInject)
     * body: RemoteAppInfo (field 1) plus RemoteTextFieldStatus
     * (field 2). Field numbers from remotemessage.proto: AppInfo
     * counter = 1, label = 10, app_package = 12; TextFieldStatus
     * counter_field = 1, value = 2, start = 3, end = 4, label = 6.
     * The counters are the session state a batch edit must echo
     * (ime_counter = AppInfo counter, field_counter = the field's
     * counter_field). Returns null when no app package is reported.
     * The field value is kept (it is the field's current content,
     * needed only to know a field exists — callers must not log
     * it, as it may hold typed text such as a password). */
    public static final class ImeStatus {
        public final int appCounter;
        public final String appPackage;
        public final String appLabel;
        public final int fieldCounter;
        public final String fieldValue;
        public final int fieldStart;
        public final int fieldEnd;
        public final String fieldLabel;

        ImeStatus(int appCounter, String appPackage, String appLabel,
                  int fieldCounter, String fieldValue,
                  int fieldStart, int fieldEnd, String fieldLabel) {
            this.appCounter = appCounter;
            this.appPackage = appPackage;
            this.appLabel = appLabel;
            this.fieldCounter = fieldCounter;
            this.fieldValue = fieldValue;
            this.fieldStart = fieldStart;
            this.fieldEnd = fieldEnd;
            this.fieldLabel = fieldLabel;
        }
    }

    public static ImeStatus parseImeStatus(byte[] body) throws IOException {
        if (body == null) {
            return null;
        }
        Proto.Field appInfo = Proto.first(Proto.parse(body), 1);
        if (appInfo == null || appInfo.bytes == null) {
            return null;
        }
        List<Proto.Field> info = Proto.parse(appInfo.bytes);
        String pkg = Proto.stringValue(info, 12);
        if (pkg == null || pkg.isEmpty()) {
            return null;
        }
        int appCounter = (int) Proto.varintValue(info, 1, 0);
        String label = Proto.stringValue(info, 10);
        int fieldCounter = 0;
        String fieldValue = "";
        int fieldStart = 0;
        int fieldEnd = 0;
        String fieldLabel = "";
        Proto.Field fieldStatus = Proto.first(Proto.parse(body), 2);
        if (fieldStatus != null && fieldStatus.bytes != null) {
            List<Proto.Field> fs = Proto.parse(fieldStatus.bytes);
            fieldCounter = (int) Proto.varintValue(fs, 1, 0);
            String value = Proto.stringValue(fs, 2);
            fieldValue = value == null ? "" : value;
            fieldStart = (int) Proto.varintValue(fs, 3, 0);
            fieldEnd = (int) Proto.varintValue(fs, 4, 0);
            String fl = Proto.stringValue(fs, 6);
            fieldLabel = fl == null ? "" : fl;
        }
        return new ImeStatus(appCounter, pkg, label == null ? "" : label,
                fieldCounter, fieldValue, fieldStart, fieldEnd, fieldLabel);
    }

    /** IME state from a field-22 (RemoteImeShowRequest) body: the
     * request carries only a RemoteTextFieldStatus (field 2), with
     * no app info. Returns a status with empty app fields, or null
     * when the body carries no usable field status. */
    public static ImeStatus parseImeShowStatus(byte[] body) throws IOException {
        if (body == null) {
            return null;
        }
        Proto.Field fieldStatus = Proto.first(Proto.parse(body), 2);
        if (fieldStatus == null || fieldStatus.bytes == null) {
            return null;
        }
        List<Proto.Field> fs = Proto.parse(fieldStatus.bytes);
        int fieldCounter = (int) Proto.varintValue(fs, 1, 0);
        String value = Proto.stringValue(fs, 2);
        int fieldStart = (int) Proto.varintValue(fs, 3, 0);
        int fieldEnd = (int) Proto.varintValue(fs, 4, 0);
        String fl = Proto.stringValue(fs, 6);
        return new ImeStatus(0, "", "", fieldCounter, value == null ? "" : value,
                fieldStart, fieldEnd, fl == null ? "" : fl);
    }

    /**
     * RemoteImeBatchEdit (field 21): the client-to-TV text message.
     * Envelope from remotemessage.proto: ime_counter field 1,
     * field_counter field 2, edit_info field 3. The counters echo
     * the last field-20/22 report (ime_counter = AppInfo counter,
     * field_counter = TextFieldStatus counter_field) — the session
     * state the TV issued; nothing is incremented or invented.
     * Each edit_info entry carries one character as its Unicode
     * code point in RemoteEditInfo.insert (field 2, the only field
     * in the published RemoteEditInfo), one entry per character, in
     * order; edit_info is repeated, per the louis49 PR #46
     * description ("edit_info should be an array").
     *
     * EXPERIMENTAL (v1.4.2): the published .proto documents the
     * envelope and the counters, but the exact text-payload wire
     * format is reconstructed, not proven — no accessible reference
     * shows the byte-level batch-edit body, and the one developer
     * report of sending batch edits got no text on screen. This
     * encoding is the hypothesis the home test decides: if the text
     * lands, the code-point form is confirmed; if not, the Details
     * log shows exactly what was sent and the format stays
     * unproven. It must never be described as working until a
     * home test proves it.
     */
    public static byte[] batchEdit(int imeCounter, int fieldCounter, String text) throws IOException {
        ByteArrayOutputStream inner = new ByteArrayOutputStream();
        Proto.writeVarintField(inner, 1, imeCounter);
        Proto.writeVarintField(inner, 2, fieldCounter);
        if (text != null) {
            for (int i = 0; i < text.length(); ) {
                int codePoint = text.codePointAt(i);
                ByteArrayOutputStream edit = new ByteArrayOutputStream();
                Proto.writeVarintField(edit, 2, codePoint);
                Proto.writeBytesField(inner, 3, edit.toByteArray());
                i += Character.charCount(codePoint);
            }
        }
        ByteArrayOutputStream msg = new ByteArrayOutputStream();
        Proto.writeBytesField(msg, FIELD_BATCH_EDIT, inner.toByteArray());
        return msg.toByteArray();
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }
}
