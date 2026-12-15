package com.niteshkumar.tvremote.direct;

import android.bluetooth.BluetoothDevice;

/**
 * Bond-first decision for the direct Bluetooth connect (v2.0.4).
 * Pure Java (only the BluetoothDevice bond-state constants, which
 * are compile-time ints), so it is desktop-tested.
 *
 * <p>Why bonding matters: the 6 Nov 2026 home test showed the HID
 * link coming up and then dropping almost immediately. The app
 * never initiated pairing — no createBond() anywhere — so the TV
 * (Bravia) accepted the HID channels, found no bond, and tore
 * the link down, almost certainly after a pairing prompt on the
 * TV went unanswered. The direct connect must therefore pair
 * first and only call hidDevice.connect() after BOND_BONDED.</p>
 */
public final class BondFlow {

    private BondFlow() {
    }

    /** What the direct connect should do next for this TV. */
    public enum Action {
        /** Already bonded: connect now (the v2.0.3 fast path). */
        CONNECT_NOW,
        /** Not bonded: start pairing first. */
        CREATE_BOND,
        /** Pairing already in progress: wait for the bond-state
         * broadcast instead of starting another one. */
        WAIT_FOR_BOND
    }

    /** Decides from {@link BluetoothDevice#getBondState()}.
     * Any unknown value is treated as not bonded — pairing
     * first is always the safe side. */
    public static Action decide(int bondState) {
        if (bondState == BluetoothDevice.BOND_BONDED) {
            return Action.CONNECT_NOW;
        }
        if (bondState == BluetoothDevice.BOND_BONDING) {
            return Action.WAIT_FOR_BOND;
        }
        return Action.CREATE_BOND;
    }

    /** Human-readable bond state, for the diagnostic log. */
    public static String stateName(int bondState) {
        if (bondState == BluetoothDevice.BOND_BONDED) {
            return "BONDED";
        }
        if (bondState == BluetoothDevice.BOND_BONDING) {
            return "BONDING";
        }
        if (bondState == BluetoothDevice.BOND_NONE) {
            return "NONE";
        }
        return "UNKNOWN(" + bondState + ")";
    }
}
