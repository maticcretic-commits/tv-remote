package com.niteshkumar.tvremote.direct;

/**
 * Bluetooth HID report descriptors + report packing (v1.9.0).
 *
 * <p>Written originally from the USB HID Usage Tables / HID 1.11
 * descriptor grammar (Usage Page, Usage, Collection, Report ID,
 * Logical Minimum/Maximum, Report Size/Count, Input) — no code
 * copied from any other remote app. A descriptor is a byte program
 * the host parses; every item below is a standard HID item with
 * its standard meaning, and the desktop tests assert the structural
 * facts (usage pages, report ids, report sizes) rather than a
 * magic byte string.</p>
 *
 * <p>One combined device, two report IDs: 1 = mouse (3 buttons,
 * relative X/Y, wheel), 2 = gamepad (16 buttons, X/Y axes, hat
 * switch). One BluetoothHidDevice registration carries both, so
 * the phone appears to the TV as a single HID device that is a
 * mouse AND a gamepad; the UI picks which report type is sent.</p>
 *
 * <p>UNVERIFIED until a home test: whether the Mi TV Stick's
 * Bluetooth stack accepts a phone as an HID device at all, and
 * whether it delivers HID mouse/gamepad input to apps. The
 * descriptor bytes themselves are desktop-tested for structure;
 * the pairing flow is home-test-only (see BUILD-REPORT-v19.md).</p>
 */
public final class HidReportDescriptor {

    private HidReportDescriptor() {
    }

    /** Report ID for mouse reports. */
    public static final int REPORT_ID_MOUSE = 1;
    /** Report ID for gamepad reports. */
    public static final int REPORT_ID_GAMEPAD = 2;

    /** Mouse report: [reportId, buttons, dx, dy, wheel] = 5 bytes. */
    public static final int MOUSE_REPORT_LENGTH = 5;
    /** Mouse report data WITHOUT the report ID: [buttons, dx, dy, wheel] = 4 bytes.
     * Android's BluetoothHidDevice.sendReport(device, id, data) takes the report
     * ID as a separate argument — the data array must NOT include it. A duplicated
     * ID shifts the payload interpretation (the stick reads dx as the ID, dy as
     * the buttons) and the cursor never moves. v2.0.7: the payload helpers below
     * are the single source of truth for what goes over the air. */
    public static final int MOUSE_REPORT_DATA_LENGTH = 4;
    /** Gamepad report: [reportId, buttonsLo, buttonsHi, x, y, hat] = 6 bytes. */
    public static final int GAMEPAD_REPORT_LENGTH = 6;
    /** Gamepad report data WITHOUT the report ID: 5 bytes. */
    public static final int GAMEPAD_REPORT_DATA_LENGTH = 5;

    /** Gamepad buttons (bit positions in the 16-bit button field). */
    public static final int GAMEPAD_BUTTON_A = 0;
    public static final int GAMEPAD_BUTTON_B = 1;
    public static final int GAMEPAD_BUTTON_X = 2;
    public static final int GAMEPAD_BUTTON_Y = 3;
    public static final int GAMEPAD_BUTTON_START = 4;
    public static final int GAMEPAD_BUTTON_SELECT = 5;

    /**
     * Combined mouse + gamepad report descriptor.
     *
     * <p>Mouse part: Generic Desktop page, Mouse usage, Application
     * collection, Pointer collection; Report ID 1; 3 buttons (Button
     * page, 1-bit each, padded to a byte); X and Y as 8-bit relative
     * values (-127..127); wheel as 8-bit relative (-127..127).
     * Gamepad part: Generic Desktop page, Game Pad usage, Application
     * collection; Report ID 2; 16 buttons (1-bit each); X and Y as
     * 8-bit absolute values (0..255); hat switch as 4 bits
     * (0..7 = 8 directions, 8 = centred), padded to a byte.</p>
     */
    public static byte[] combinedDescriptor() {
        return new byte[]{
            // ---- Mouse, report ID 1 ----
            (byte) 0x05, (byte) 0x01,        // Usage Page (Generic Desktop)
            (byte) 0x09, (byte) 0x02,        // Usage (Mouse)
            (byte) 0xA1, (byte) 0x01,        // Collection (Application)
            (byte) 0x09, (byte) 0x01,        //   Usage (Pointer)
            (byte) 0xA1, (byte) 0x00,        //   Collection (Physical)
            (byte) 0x85, (byte) 0x01,        //     Report ID (1)
            (byte) 0x05, (byte) 0x09,        //     Usage Page (Button)
            (byte) 0x19, (byte) 0x01,        //     Usage Minimum (1)
            (byte) 0x29, (byte) 0x03,        //     Usage Maximum (3)
            (byte) 0x15, (byte) 0x00,        //     Logical Minimum (0)
            (byte) 0x25, (byte) 0x01,        //     Logical Maximum (1)
            (byte) 0x95, (byte) 0x03,        //     Report Count (3)
            (byte) 0x75, (byte) 0x01,        //     Report Size (1)
            (byte) 0x81, (byte) 0x02,        //     Input (Data, Variable, Absolute)
            (byte) 0x95, (byte) 0x01,        //     Report Count (1)
            (byte) 0x75, (byte) 0x05,        //     Report Size (5)
            (byte) 0x81, (byte) 0x03,        //     Input (Constant, Variable, Absolute)
            (byte) 0x05, (byte) 0x01,        //     Usage Page (Generic Desktop)
            (byte) 0x09, (byte) 0x30,        //     Usage (X)
            (byte) 0x09, (byte) 0x31,        //     Usage (Y)
            (byte) 0x09, (byte) 0x38,        //     Usage (Wheel)
            (byte) 0x15, (byte) 0x81,        //     Logical Minimum (-127)
            (byte) 0x25, (byte) 0x7F,        //     Logical Maximum (127)
            (byte) 0x75, (byte) 0x08,        //     Report Size (8)
            (byte) 0x95, (byte) 0x03,        //     Report Count (3)
            (byte) 0x81, (byte) 0x06,        //     Input (Data, Variable, Relative)
            (byte) 0xC0,                      //   End Collection
            (byte) 0xC0,                      // End Collection
            // ---- Gamepad, report ID 2 ----
            (byte) 0x05, (byte) 0x01,        // Usage Page (Generic Desktop)
            (byte) 0x09, (byte) 0x05,        // Usage (Game Pad)
            (byte) 0xA1, (byte) 0x01,        // Collection (Application)
            (byte) 0x85, (byte) 0x02,        //   Report ID (2)
            (byte) 0x05, (byte) 0x09,        //   Usage Page (Button)
            (byte) 0x19, (byte) 0x01,        //   Usage Minimum (1)
            (byte) 0x29, (byte) 0x10,        //   Usage Maximum (16)
            (byte) 0x15, (byte) 0x00,        //   Logical Minimum (0)
            (byte) 0x25, (byte) 0x01,        //   Logical Maximum (1)
            (byte) 0x75, (byte) 0x01,        //   Report Size (1)
            (byte) 0x95, (byte) 0x10,        //   Report Count (16)
            (byte) 0x81, (byte) 0x02,        //   Input (Data, Variable, Absolute)
            (byte) 0x05, (byte) 0x01,        //   Usage Page (Generic Desktop)
            (byte) 0x09, (byte) 0x30,        //   Usage (X)
            (byte) 0x09, (byte) 0x31,        //   Usage (Y)
            (byte) 0x15, (byte) 0x00,        //   Logical Minimum (0)
            (byte) 0x25, (byte) 0xFF,        //   Logical Maximum (255)
            (byte) 0x75, (byte) 0x08,        //   Report Size (8)
            (byte) 0x95, (byte) 0x02,        //   Report Count (2)
            (byte) 0x81, (byte) 0x02,        //   Input (Data, Variable, Absolute)
            (byte) 0x09, (byte) 0x39,        //   Usage (Hat switch)
            (byte) 0x15, (byte) 0x00,        //   Logical Minimum (0)
            (byte) 0x25, (byte) 0x07,        //   Logical Maximum (7)
            (byte) 0x35, (byte) 0x00,        //   Physical Minimum (0)
            (byte) 0x46, (byte) 0x3B, (byte) 0x01, // Physical Maximum (315)
            (byte) 0x65, (byte) 0x14,        //   Unit (English Rotation, degrees)
            (byte) 0x75, (byte) 0x04,        //   Report Size (4)
            (byte) 0x95, (byte) 0x01,        //   Report Count (1)
            (byte) 0x81, (byte) 0x02,        //   Input (Data, Variable, Absolute)
            (byte) 0x75, (byte) 0x04,        //   Report Size (4)
            (byte) 0x95, (byte) 0x01,        //   Report Count (1)
            (byte) 0x81, (byte) 0x03,        //   Input (Constant, Variable, Absolute)
            (byte) 0xC0,                      // End Collection
        };
    }

    /**
     * Mouse-only report descriptor (v2.0.7): the mouse section of
     * {@link #combinedDescriptor()} on its own, no gamepad section.
     * The composite mouse+gamepad descriptor is the prime suspect
     * for "connected but no cursor" — some host stacks fail to bind
     * the pointer interface of a composite device — so the
     * diagnostic path registers mouse-only first and the gamepad
     * returns only after mouse-only passes. A descriptor change
     * needs a fresh host pairing: the TV must forget the old
     * pairing and pair again, or the change has no effect.
     */
    public static byte[] mouseOnlyDescriptor() {
        return new byte[]{
            (byte) 0x05, (byte) 0x01,        // Usage Page (Generic Desktop)
            (byte) 0x09, (byte) 0x02,        // Usage (Mouse)
            (byte) 0xA1, (byte) 0x01,        // Collection (Application)
            (byte) 0x09, (byte) 0x01,        //   Usage (Pointer)
            (byte) 0xA1, (byte) 0x00,        //   Collection (Physical)
            (byte) 0x85, (byte) 0x01,        //     Report ID (1)
            (byte) 0x05, (byte) 0x09,        //     Usage Page (Button)
            (byte) 0x19, (byte) 0x01,        //     Usage Minimum (1)
            (byte) 0x29, (byte) 0x03,        //     Usage Maximum (3)
            (byte) 0x15, (byte) 0x00,        //     Logical Minimum (0)
            (byte) 0x25, (byte) 0x01,        //     Logical Maximum (1)
            (byte) 0x95, (byte) 0x03,        //     Report Count (3)
            (byte) 0x75, (byte) 0x01,        //     Report Size (1)
            (byte) 0x81, (byte) 0x02,        //     Input (Data, Variable, Absolute)
            (byte) 0x95, (byte) 0x01,        //     Report Count (1)
            (byte) 0x75, (byte) 0x05,        //     Report Size (5)
            (byte) 0x81, (byte) 0x03,        //     Input (Constant, Variable, Absolute)
            (byte) 0x05, (byte) 0x01,        //     Usage Page (Generic Desktop)
            (byte) 0x09, (byte) 0x30,        //     Usage (X)
            (byte) 0x09, (byte) 0x31,        //     Usage (Y)
            (byte) 0x09, (byte) 0x38,        //     Usage (Wheel)
            (byte) 0x15, (byte) 0x81,        //     Logical Minimum (-127)
            (byte) 0x25, (byte) 0x7F,        //     Logical Maximum (127)
            (byte) 0x75, (byte) 0x08,        //     Report Size (8)
            (byte) 0x95, (byte) 0x03,        //     Report Count (3)
            (byte) 0x81, (byte) 0x06,        //     Input (Data, Variable, Relative)
            (byte) 0xC0,                      //   End Collection
            (byte) 0xC0,                      // End Collection
        };
    }

    /** Packs a mouse report. dx/dy are clamped to -127..127; wheel to -127..127. */
    public static byte[] mouseReport(int buttons, int dx, int dy, int wheel) {
        byte[] report = new byte[MOUSE_REPORT_LENGTH];
        report[0] = (byte) REPORT_ID_MOUSE;
        byte[] data = mouseReportData(buttons, dx, dy, wheel);
        System.arraycopy(data, 0, report, 1, data.length);
        return report;
    }

    /**
     * Packs the mouse report DATA — the exact bytes for
     * sendReport(device, REPORT_ID_MOUSE, data). No report-ID byte:
     * the ID travels in sendReport's id argument. dx/dy are clamped
     * to -127..127; wheel to -127..127.
     */
    public static byte[] mouseReportData(int buttons, int dx, int dy, int wheel) {
        byte[] data = new byte[MOUSE_REPORT_DATA_LENGTH];
        data[0] = (byte) (buttons & 0x07);
        data[1] = (byte) clamp127(dx);
        data[2] = (byte) clamp127(dy);
        data[3] = (byte) clamp127(wheel);
        return data;
    }

    /**
     * Fixed synthetic mouse report data for the isolation test
     * (v2.0.7): no buttons, +5 right, no vertical, no wheel — sent
     * every 100 ms with gyro, tap detector and gamepad output
     * disabled. If the cursor moves in this mode but not in gyro
     * mode, the gyro-to-delta pipeline is the problem; if it does
     * not move even in this mode, the problem is entirely in the
     * descriptor / report-ID / binding layer.
     */
    public static byte[] syntheticMouseReportData() {
        return mouseReportData(0, 5, 0, 0);
    }

    /**
     * Packs a gamepad report. x/y are 0..255 (128 = centred); hat is
     * 0..7 for the eight directions, 8 = centred (the 4-bit field's
     * null value — the descriptor's Logical Maximum is 7, so 8 reads
     * as "no direction"; the padding nibble carries it).
     */
    public static byte[] gamepadReport(int buttons, int x, int y, int hat) {
        byte[] report = new byte[GAMEPAD_REPORT_LENGTH];
        report[0] = (byte) REPORT_ID_GAMEPAD;
        byte[] data = gamepadReportData(buttons, x, y, hat);
        System.arraycopy(data, 0, report, 1, data.length);
        return report;
    }

    /** Packs the gamepad report DATA (no report-ID byte) for sendReport. */
    public static byte[] gamepadReportData(int buttons, int x, int y, int hat) {
        byte[] data = new byte[GAMEPAD_REPORT_DATA_LENGTH];
        data[0] = (byte) (buttons & 0xFF);
        data[1] = (byte) ((buttons >> 8) & 0xFF);
        data[2] = (byte) clamp255(x);
        data[3] = (byte) clamp255(y);
        int hatValue = hat < 0 || hat > 8 ? 8 : hat;
        data[4] = (byte) (hatValue & 0x0F);
        return data;
    }

    /** Hat-switch value for a D-pad direction: -1 = centred (8). */
    public static int hatForDirection(int dpadKeyCode) {
        switch (dpadKeyCode) {
            case 19: return 0; // DPAD_UP
            case 22: return 2; // DPAD_RIGHT
            case 20: return 4; // DPAD_DOWN
            case 21: return 6; // DPAD_LEFT
            default: return 8; // centred
        }
    }

    private static int clamp127(int v) {
        return v < -127 ? -127 : (v > 127 ? 127 : v);
    }

    private static int clamp255(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }
}
