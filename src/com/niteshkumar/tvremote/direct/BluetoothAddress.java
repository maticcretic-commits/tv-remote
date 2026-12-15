package com.niteshkumar.tvremote.direct;

/**
 * A TV's Bluetooth address (v2.0.3): 6 hex pairs separated by
 * colons, e.g. "AA:BB:CC:DD:EE:FF". Pure Java, no Android classes,
 * so it is desktop-tested.
 *
 * <p>Why an address at all: the TV keeps searching for Bluetooth
 * and then drops the phone, so waiting for the TV to find us
 * (discoverable + "Add accessory") never completes. With the TV's
 * address saved, the app can connect to that TV directly
 * (BluetoothAdapter.getRemoteDevice + BluetoothHidDevice.connect)
 * instead of depending on the TV's scanning. The field is empty
 * by default — the user types the address in Settings — and
 * nothing is ever hardcoded: the address belongs to the TV's
 * profile, typed in by its owner.</p>
 *
 * <p>Validation is strict on purpose: getRemoteDevice() throws
 * IllegalArgumentException on a malformed address, so an invalid
 * value must be refused at save time (old value kept) and never
 * reach the Bluetooth stack.</p>
 */
public final class BluetoothAddress {

    private BluetoothAddress() {
    }

    /** The route "Start Bluetooth HID" should take. */
    public enum Route {
        /** An address is saved and Bluetooth is on: connect to it
         * directly instead of waiting for the TV to find us. */
        DIRECT,
        /** No address saved: the v2.0.2 flow — discoverable, wait
         * for the TV to connect. */
        WAIT_FOR_TV,
        /** Bluetooth is off: nothing can connect; say so plainly. */
        NEED_BLUETOOTH
    }

    /** True when the value is exactly 6 hex pairs separated by
     * colons (case-insensitive). Null, blank, and anything else
     * is false — never trust a half-typed address. */
    public static boolean isValid(String address) {
        if (address == null) {
            return false;
        }
        String value = address.trim();
        if (value.length() != 17) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (i % 3 == 2) {
                if (c != ':') {
                    return false;
                }
            } else if (!isHex(c)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9')
                || (c >= 'a' && c <= 'f')
                || (c >= 'A' && c <= 'F');
    }

    /** Trims and upper-cases a valid address; returns "" for
     * anything else (null, blank, or invalid). Callers store the
     * normalized form so "aa:bb:…" and "AA:BB:…" are one value. */
    public static String normalize(String address) {
        if (!isValid(address)) {
            return "";
        }
        return address.trim().toUpperCase();
    }

    /** Which route "Start Bluetooth HID" should take for this
     * saved address and Bluetooth state. An invalid saved value
     * is treated as no address (it can never be saved through
     * the UI, but an old or hand-edited record must not crash
     * the flow — it falls back to waiting for the TV). */
    public static Route route(String bluetoothAddress, boolean bluetoothOn) {
        if (!bluetoothOn) {
            return Route.NEED_BLUETOOTH;
        }
        return isValid(bluetoothAddress) ? Route.DIRECT : Route.WAIT_FOR_TV;
    }
}
