package com.niteshkumar.tvremote.direct;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;

import java.net.InetAddress;
import java.util.HashSet;
import java.util.Set;

/**
 * v1.8.0: finds Android TV / Google TV devices on the home Wi-Fi
 * by mDNS, so the user taps a TV by NAME and never types an IP.
 *
 * <p>Service type {@link #SERVICE_TYPE} — verified from four
 * independent fetched sources, recorded in PROTOCOL.md ("mDNS
 * discovery", v1.8.0): Skiff's README, a Home Assistant zeroconf
 * log line, the androidtvremote2 deployment docs, and gtv-remote.
 * The TV's Android TV Remote Service announces itself under this
 * type; the instance name is the TV's friendly name (e.g.
 * "Living room TV") and the advertised port is 6466, the
 * remote/command port. Pairing stays on 6467 and is untouched by
 * this class.</p>
 *
 * <p>Framework APIs only — no third-party libraries, no code
 * copied from any other remote app. {@link android.net.nsd.NsdManager}
 * and {@link WifiManager.MulticastLock} exist since API 16, so the
 * app's minSdk 24 covers them. Two normal (install-time, no
 * runtime prompt) permissions are required: CHANGE_WIFI_MULTICAST_STATE
 * for the multicast lock — without it mDNS replies may never reach
 * the app — and ACCESS_WIFI_STATE, used here only to say plainly
 * when Wi-Fi itself is off.</p>
 *
 * <p>Threading: start() must be called on the main thread; the
 * NsdManager callbacks then arrive on the main thread too. stop()
 * is safe to call twice and from onPause/onDestroy.</p>
 */
public final class TvDiscovery {

    /** mDNS service type for the Android TV Remote Service. */
    public static final String SERVICE_TYPE = "_androidtvremote2._tcp";
    /** The remote/command port the service advertises (pairing is 6467). */
    public static final int REMOTE_PORT = 6466;
    /** The pairing port, for callers that create a new profile. */
    public static final int PAIRING_PORT = 6467;

    /** Callbacks on the main thread. */
    public interface Listener {
        /** A TV answered discovery with a resolvable address. */
        void onTvFound(String serviceName, String ip, int port);

        /** A previously seen TV stopped announcing itself. */
        void onTvLost(String serviceName);

        /** Discovery could not run at all (plain-language reason). */
        void onDiscoveryFailed(String reason);
    }

    private final Context appContext;
    private final Listener listener;
    private NsdManager nsdManager;
    private WifiManager.MulticastLock multicastLock;
    private NsdManager.DiscoveryListener discoveryListener;
    private final Set<String> resolving = new HashSet<String>();
    private boolean started;
    /** Callbacks dropped because they arrived after stop() (v2.0.6
     * crash fix): the framework can deliver a queued onServiceFound /
     * onServiceResolved after stopServiceDiscovery returns. The count
     * is visible to the app log so a home test can show the guard
     * firing. Never throws. */
    private int droppedPostStopCallbacks;

    /** How many post-stop callbacks this instance dropped. */
    public int droppedPostStopCallbacks() {
        return droppedPostStopCallbacks;
    }

    public TvDiscovery(Context context, Listener listener) {
        this.appContext = context.getApplicationContext();
        this.listener = listener;
    }

    /** Starts discovery. Safe to call when already started (no-op).
     * Reports failure through the listener instead of throwing. */
    public void start() {
        if (started) {
            return;
        }
        WifiManager wifi = (WifiManager) appContext.getSystemService(Context.WIFI_SERVICE);
        if (wifi == null || !wifi.isWifiEnabled()) {
            listener.onDiscoveryFailed("Wi-Fi is off — turn Wi-Fi on and try again.");
            return;
        }
        nsdManager = (NsdManager) appContext.getSystemService(Context.NSD_SERVICE);
        if (nsdManager == null) {
            listener.onDiscoveryFailed("This phone cannot search the Wi-Fi for TVs.");
            return;
        }
        multicastLock = wifi.createMulticastLock("tvremote-discovery");
        multicastLock.setReferenceCounted(true);
        multicastLock.acquire();
        discoveryListener = new NsdManager.DiscoveryListener() {
            @Override
            public void onStartDiscoveryFailed(String serviceType, int errorCode) {
                listener.onDiscoveryFailed("Could not start the Wi-Fi search (error "
                        + errorCode + ").");
            }

            @Override
            public void onStopDiscoveryFailed(String serviceType, int errorCode) {
                // Stopping already failed; nothing the user can fix.
            }

            @Override
            public void onDiscoveryStarted(String serviceType) {
                // Searching; results arrive via onServiceFound.
            }

            @Override
            public void onDiscoveryStopped(String serviceType) {
                // Expected after stop().
            }

            @Override
            public void onServiceFound(final NsdServiceInfo service) {
                // v2.0.6: a callback queued before stop() still runs
                // afterwards — never deliver it to the app.
                if (!started) {
                    droppedPostStopCallbacks++;
                    return;
                }
                resolve(service);
            }

            @Override
            public void onServiceLost(NsdServiceInfo service) {
                // v2.0.6: same post-stop guard as onServiceFound.
                if (!started) {
                    droppedPostStopCallbacks++;
                    return;
                }
                listener.onTvLost(service.getServiceName());
            }
        };
        started = true;
        // v2.0.6: discoverServices throws IllegalArgumentException
        // when the framework still holds a previous discovery for
        // this listener (stop is asynchronous) — report it through
        // the listener instead of throwing on the main thread.
        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD,
                    discoveryListener);
        } catch (IllegalArgumentException e) {
            started = false;
            discoveryListener = null;
            nsdManager = null;
            if (multicastLock != null && multicastLock.isHeld()) {
                multicastLock.release();
            }
            multicastLock = null;
            listener.onDiscoveryFailed("Could not start the Wi-Fi search (already running).");
        }
    }

    /** Stops discovery and releases the multicast lock. Safe to
     * call twice or when never started. */
    public void stop() {
        if (!started) {
            return;
        }
        started = false;
        resolving.clear();
        try {
            if (nsdManager != null && discoveryListener != null) {
                nsdManager.stopServiceDiscovery(discoveryListener);
            }
        } catch (IllegalArgumentException ignored) {
            // Already stopped by the framework; nothing to do.
        }
        discoveryListener = null;
        nsdManager = null;
        if (multicastLock != null && multicastLock.isHeld()) {
            multicastLock.release();
        }
        multicastLock = null;
    }

    public boolean isStarted() {
        return started;
    }

    private void resolve(final NsdServiceInfo service) {
        // v2.0.6 crash fix (audit 2, Finding 1): stop() nulls
        // nsdManager, but a callback queued before stop() still runs
        // afterwards on the main thread — dereferencing nsdManager
        // here then throws NullPointerException and kills the app
        // the instant a TV is tapped (every tap path stops discovery
        // first). Never resolve after stop; count the drop.
        if (!started) {
            droppedPostStopCallbacks++;
            return;
        }
        final NsdManager manager = nsdManager;
        if (manager == null) {
            droppedPostStopCallbacks++;
            return;
        }
        final String name = service.getServiceName();
        if (name == null || name.trim().isEmpty() || !resolving.add(name)) {
            return;
        }
        manager.resolveService(service, new NsdManager.ResolveListener() {
            @Override
            public void onResolveFailed(NsdServiceInfo serviceInfo, int errorCode) {
                resolving.remove(name);
                // A single unresolvable announcement is not fatal:
                // other TVs may still resolve. No user-facing error.
            }

            @Override
            public void onServiceResolved(NsdServiceInfo serviceInfo) {
                resolving.remove(name);
                // v2.0.6: a resolve in flight when stop() ran must
                // not deliver a stale TV — in AUTO mode it could
                // reconnect the old TV after a switch.
                if (!started) {
                    droppedPostStopCallbacks++;
                    return;
                }
                // getHost() is deprecated from API 34 in favour of
                // getHostAddresses(), but it still returns the first
                // address on every API level this app runs on
                // (minSdk 24, targetSdk 35), and avoids an API-34
                // branch for a one-line call.
                InetAddress host = serviceInfo.getHost();
                if (host == null) {
                    return;
                }
                String ip = host.getHostAddress();
                if (ip == null || ip.isEmpty()) {
                    return;
                }
                listener.onTvFound(serviceInfo.getServiceName(), ip,
                        serviceInfo.getPort());
            }
        });
    }
}
