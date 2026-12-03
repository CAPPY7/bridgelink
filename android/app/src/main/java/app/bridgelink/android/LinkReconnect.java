package app.bridgelink.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;

import app.bridgelink.android.protocol.BrowseAgain;
import app.bridgelink.android.protocol.BrowsePort;
import app.bridgelink.android.protocol.HostMerge;
import app.bridgelink.android.protocol.LinkLog;
import app.bridgelink.android.protocol.LinkState;

/** Finds a saved Mac again and reconnects on the port Bonjour reports. */
final class LinkReconnect {
    private final LinkCore core;
    private MacBrowser browser;
    private ConnectivityManager.NetworkCallback networkCallback;

    LinkReconnect(LinkCore core) {
        this.core = core;
    }

    void reconnectSaved() {
        SharedPreferences prefs = Prefs.open(core);
        String host = prefs.getString("host", "");
        String token = prefs.getString("token", "");
        if (host == null || host.isEmpty() || token == null || token.length() < 16) return;
        connectSaved(host, portOf(prefs));
    }

    void browseSaved() {
        if (browser != null) return;
        String pinned = Prefs.open(core).getString("fp", "");
        browser = new MacBrowser(core, new MacBrowser.Callback() {
            @Override
            public void onHost(String host, int port) {
                found(host, port);
            }

            @Override
            public void onStatus(String status) {
                if (status != null) core.publish(status, null);
            }

            @Override
            public void onStopped() {
                browser = null;
            }
        }, pinned);
        browser.start();
    }

    private boolean loopArmed;

    /** Bonjour, or a test, reports the Mac's current port. The phone connects there with the saved token. */
    void found(String host, int port) {
        if (host == null || host.isEmpty()) return;
        int found = BrowsePort.use(port, portOf(Prefs.open(core)));
        SharedPreferences prefs = Prefs.open(core);
        String saved = prefs.getString("hosts", "");
        prefs.edit()
                .putString("host", host)
                .putString("port", Integer.toString(found))
                .putString("hosts", HostMerge.merge(saved, host))
                .apply();
        LinkLog.i("browse host=" + host + " port=" + found);
        // Already linked: a late Bonjour answer must not tear down a working link.
        if (!BrowsePort.reconnectAfterFound(core.paired, host.equals(core.lastHost) && found == core.lastPort)) return;
        core.lastHost = host;
        core.lastPort = found;
        core.connectPace.reset();
        core.publish("Found the Mac on this Wi-Fi. Connecting…", null);
        core.main.post(() -> core.connect(host, found, ""));
    }

    /** From the second miss, keep looking every 30 seconds until the phone is linked. */
    void keepBrowsing() {
        if (loopArmed) return;
        loopArmed = true;
        core.main.postDelayed(this::browseTick, 30_000);
    }

    private void browseTick() {
        if (core.paired || core.linkState.phase == LinkState.Phase.FATAL) {
            loopArmed = false;
            return;
        }
        if (BrowseAgain.shouldBrowse(core.linkState.attempt)) browseSaved();
        core.main.postDelayed(this::browseTick, 30_000);
    }

    void watchNetwork() {
        ConnectivityManager manager = (ConnectivityManager) core.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null || networkCallback != null) return;
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                SharedPreferences prefs = Prefs.open(core);
                String saved = prefs.getString("host", "");
                String token = prefs.getString("token", "");
                if (token == null || token.length() < 16) return;
                java.util.List<String> targets = dialAfterWifiLoss(saved, "");
                if (targets.isEmpty()) return;
                String host = targets.get(0);
                int port = portOf(prefs);
                core.main.post(() -> {
                    if (!LinkState.networkShouldConnect(core.linkState.phase, core.paired)) return;
                    core.connectPace.reset();
                    core.connect(host, port, "");
                });
            }

            @Override
            public void onLost(Network network) {
                core.main.post(() -> onWifiLost());
            }
        };
        manager.registerDefaultNetworkCallback(networkCallback);
    }

    /** Wi-Fi gone. Drop the link. Dial only the saved Mac host and a Bonjour result, never another server. */
    void onWifiLost() {
        core.paired = false;
        core.publish(statusAfterWifiLoss(), null);
    }

    static String statusAfterWifiLoss() {
        return "Not connected. The Mac's Wi-Fi is off.";
    }

    static java.util.List<String> dialAfterWifiLoss(String savedHost, String bonjourHost) {
        java.util.ArrayList<String> targets = new java.util.ArrayList<>();
        addDial(targets, savedHost);
        addDial(targets, bonjourHost);
        return targets;
    }

    private static void addDial(java.util.List<String> targets, String host) {
        if (host == null) return;
        String trimmed = host.trim();
        if (trimmed.isEmpty() || targets.contains(trimmed)) return;
        targets.add(trimmed);
    }

    void unregister() {
        if (networkCallback == null) return;
        ConnectivityManager manager = (ConnectivityManager) core.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager != null) {
            try {
                manager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
        }
        networkCallback = null;
    }

    void stop() {
        if (browser != null) browser.stop();
        browser = null;
    }

    private void connectSaved(String host, int port) {
        core.connect(host, port, "");
    }

    static int portOf(SharedPreferences prefs) {
        int port = 8787;
        try {
            port = Integer.parseInt(prefs.getString("port", "8787"));
        } catch (Exception ignored) {
        }
        return port;
    }
}
