package app.bridgelink.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import com.google.gson.JsonObject;

import app.bridgelink.android.protocol.BrowseAgain;
import app.bridgelink.android.protocol.Dedup;
import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.Features;
import app.bridgelink.android.protocol.MediaQueue;
import app.bridgelink.android.protocol.MediaWatch;
import app.bridgelink.android.protocol.StageFour;
import app.bridgelink.android.protocol.Frame;
import app.bridgelink.android.protocol.FrameChannel;
import app.bridgelink.android.protocol.HelloPlan;
import app.bridgelink.android.protocol.LinkFailure;
import app.bridgelink.android.protocol.LinkLog;
import app.bridgelink.android.protocol.SleepCopy;
import app.bridgelink.android.protocol.LinkState;
import app.bridgelink.android.protocol.MacList;
import app.bridgelink.android.protocol.Outbox;
import app.bridgelink.android.protocol.PairGate;
import app.bridgelink.android.protocol.ServiceDoor;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;

class LinkCore extends Service {
    public static final String ACTION_CONNECT = "app.bridgelink.android.CONNECT";
    public static final String ACTION_SEND = "app.bridgelink.android.SEND";
    public static final String ACTION_STOP_RING = "app.bridgelink.android.STOP_RING";
    public static final String ACTION_CONFIRM = "app.bridgelink.android.CONFIRM";
    public static final String ACTION_FORGET = "app.bridgelink.android.FORGET";
    public static final String ACTION_FIND_MAC = "app.bridgelink.android.FIND_MAC";
    public static final String EVENT = "app.bridgelink.android.EVENT";
    public static final String EXTRA_HOST = "host";
    public static final String EXTRA_PORT = "port";
    public static final String EXTRA_PIN = "pin";
    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_BODY = "body";
    public static final String EXTRA_STATUS = "status";
    public static final String EXTRA_LINE = "line";
    public static final String EXTRA_LINKED = "linked";
    public static final String EXTRA_PHASE = "phase";
    public static final String EXTRA_TRANSFER = "transfer";
    public static final String EXTRA_MATCH = "matchShown";

    static final String CHANNEL = "link";
    static final String FILES_CHANNEL = "files";
    static final String RING_CHANNEL = "find";
    static final int NOTE_ID = 1;
    static final int RING_ID = 2;

    private final IBinder binder = new LocalBinder();
    final Outbox outbox = new Outbox();
    private final MediaQueue media = new MediaQueue();
    private final AtomicBoolean mediaPumping = new AtomicBoolean();
    private static volatile Runnable needKey;
    final AtomicInteger generation = new AtomicInteger();
    final Dedup seen = new Dedup(500);
    final ConcurrentHashMap<String, Long> fileHave = new ConcurrentHashMap<>();
    final Set<String> ackFresh = ConcurrentHashMap.newKeySet();
    final Handler main = new Handler(Looper.getMainLooper());
    private static final Object PARK = new Object();
    private static final ArrayDeque<Intent> parked = new ArrayDeque<>();
    static volatile LinkCore running;
    final LinkDesk desk = new LinkDesk(this);
    private final LinkReceive receive = new LinkReceive(this);
    final ReceivePace receivePace = new ReceivePace(this);

    private volatile Attempt attempt;
    volatile boolean paired;
    volatile String lastHost = "";
    volatile int lastPort = 8787;
    final LinkState linkState = new LinkState();
    FileBridge files;
    private BroadcastReceiver batteryWatch;
    private final List<String> pendingHosts = new ArrayList<>();
    volatile long lastRx;
    volatile String sessionFp = "";
    volatile String matchCode = "";
    final AtomicBoolean fileCancel = new AtomicBoolean();
    volatile String sasPhoneNonce = "";
    volatile String sasMacNonce = "";
    volatile app.bridgelink.android.protocol.PairPath.Kind pairPath = app.bridgelink.android.protocol.PairPath.Kind.NONE;
    volatile String macCommit = "";
    LeaveWatch leave;
    PhoneFive five;
    PhoneSix six;
    final LinkReconnect reconnect = new LinkReconnect(this);
    volatile boolean macAsleep;
    private int connectAttempt;
    final app.bridgelink.android.protocol.RetryPace connectPace = new app.bridgelink.android.protocol.RetryPace();
    final app.bridgelink.android.protocol.SilentRetry silentRetry = app.bridgelink.android.protocol.SilentRetry.create();
    final Runnable heartbeat = new Runnable() {
        @Override
        public void run() {
            if (!paired) return;
            if (lastRx > 0 && System.currentTimeMillis() - lastRx > 45_000) {
                closeSocket();
                return;
            }
            send("ping", "");
            if (leave != null) leave.tick();
            if (six != null) six.autoTick(System.currentTimeMillis());
            desk.sendNowPlaying();
            main.postDelayed(this, 20_000);
        }
    };

    void installChannels() {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "BridgeLink", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Phone to Mac link");
        manager().createNotificationChannel(channel);
        NotificationChannel ring = new NotificationChannel(RING_CHANNEL, "Find my phone", NotificationManager.IMPORTANCE_HIGH);
        ring.setDescription("Rings even when the phone is on silent");
        ring.setBypassDnd(true);
        manager().createNotificationChannel(ring);
        NotificationChannel filesChannel = new NotificationChannel(FILES_CHANNEL, "Files from the Mac", NotificationManager.IMPORTANCE_DEFAULT);
        filesChannel.setDescription("A file arrived from the Mac");
        manager().createNotificationChannel(filesChannel);
    }

    public class LocalBinder extends Binder {
        public LinkCore getService() {
            return LinkCore.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        installChannels();
        files = new FileBridge(this);
        five = new PhoneFive(this, new PhoneFive.Out() {
            public void frame(String type, JsonObject payload) throws Exception {
                writeEnvelope(Envelope.make(type, "android", payload));
            }
            public void status(String line) { publish(line, null); }
            public long have(String id) {
                return app.bridgelink.android.protocol.FolderAck.resume(fileHave.get(id), ackFresh.contains(id));
            }
            public void dropAck(String id) { dropFolderAck(id); }
            public boolean linkedNow() { return paired; }
        });
        six = new PhoneSix(this, new PhoneSix.Out() {
            public void frame(String type, JsonObject payload) throws Exception {
                writeEnvelope(Envelope.make(type, "android", payload));
            }
            public void status(String line) { publish(line, null); }
        }, new PhoneSix.Gates() {
            public boolean paired() { return paired; }
            public String flags() { return Prefs.open(LinkCore.this).getString("flags", ""); }
            public boolean mirrorActive() { return MirrorService.active(); }
        });
        running = this;
        reconnect.watchNetwork();
        batteryWatch = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (paired) desk.sendBattery();
            }
        };
        ContextCompat.registerReceiver(this, batteryWatch, new IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED);
        desk.watchClipboard();
        leave = new LeaveWatch(this, new LeaveWatch.Sink() {
            @Override
            public void lock() {
                send("lock", "away");
            }

            @Override
            public void status(String text) {
                publish(text, null);
            }
        });
        leave.start();
        flushParked();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startInForeground(paired ? "Paired with the Mac" : "Not connected");
        running = this;
        flushParked();
        if (intent == null) {
            reconnect.reconnectSaved();
            return START_STICKY;
        }
        handleCommand(intent);
        return START_STICKY;
    }

    private void handleCommand(Intent intent) {
        String action = intent.getAction();
        if (ACTION_CONNECT.equals(action)) {
            connect(
                    intent.getStringExtra(EXTRA_HOST),
                    intent.getIntExtra(EXTRA_PORT, 8787),
                    intent.getStringExtra(EXTRA_PIN)
            );
        } else if (ACTION_SEND.equals(action)) {
            String kind = intent.getStringExtra(EXTRA_KIND);
            if ("file".equals(kind)) desk.sendFile(intent.getStringExtra(EXTRA_BODY));
            else if ("files".equals(kind)) desk.sendFiles(intent.getStringExtra(EXTRA_BODY));
            else if ("link".equals(kind)) desk.sendLink(intent.getStringExtra(EXTRA_BODY));
            else if ("notify".equals(kind)) desk.sendNotify(intent);
            else if ("notify_dismiss".equals(kind)) desk.sendDismiss(intent.getStringExtra("key"));
            else if ("call".equals(kind)) desk.sendCall(intent);
            else if ("sync-calls".equals(kind)) desk.syncCalls();
            else if ("otp".equals(kind)) desk.sendOtp(intent.getStringExtra(EXTRA_BODY));
            else if ("sms_in".equals(kind) && five != null) {
                five.smsIn(safe(intent.getStringExtra("address")) + "\n" + safe(intent.getStringExtra(EXTRA_BODY)));
            }
            else if ("sms_local".equals(kind) && five != null) {
                int sim = 0;
                try {
                    sim = Integer.parseInt(safe(intent.getStringExtra("sim")).trim());
                } catch (NumberFormatException ignored) {
                }
                int chosen = sim;
                five.sendLocalSms(intent.getStringExtra("address"), intent.getStringExtra(EXTRA_BODY), chosen);
            }
            else if ("cancel-file".equals(kind)) { fileCancel.set(true); receivePace.cancelAll(); }
            else if ("lock-refresh".equals(kind) && leave != null) leave.start();
            else send(kind, intent.getStringExtra(EXTRA_BODY));
        } else if (ACTION_STOP_RING.equals(action)) {
            desk.stopRing();
            send("find_stop", "");
        } else if (ACTION_CONFIRM.equals(action)) {
            new Thread(this::confirmSas, "bridgelink-confirm").start();
        } else if (ACTION_FORGET.equals(action)) {
            new Thread(this::forgetMac, "bridgelink-forget").start();
        } else if (ACTION_FIND_MAC.equals(action)) {
            send("find_mac", "");
        }
    }

    /** Used by background callers. Never throws if Android blocks a foreground start. */
    public static void post(Context context, Intent intent) {
        LinkCore current = running;
        ServiceDoor.Result result = ServiceDoor.deliver(current != null, () -> {
            LinkCore live = running;
            if (live != null) live.handleCommand(intent);
        }, () -> ContextCompat.startForegroundService(context, intent), ticket -> {
            synchronized (PARK) {
                parked.offer(ticket);
            }
        }, intent);
        if (result.notice != null) notifyReconnect(context);
    }

    private void flushParked() {
        List<Intent> waiting = new ArrayList<>();
        synchronized (PARK) {
            waiting.addAll(parked);
            parked.clear();
        }
        for (Intent intent : waiting) handleCommand(intent);
    }

    private static void notifyReconnect(Context context) {
        NotificationManager notifications = (NotificationManager) context.getSystemService(NOTIFICATION_SERVICE);
        if (notifications == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL, "BridgeLink", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Phone to Mac link");
        notifications.createNotificationChannel(channel);
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(context, 3, open, PendingIntent.FLAG_IMMUTABLE);
        Notification note = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("BridgeLink")
                .setContentText(ServiceDoor.RECONNECT)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build();
        notifications.notify(3, note);
    }

    @Override
    public void onDestroy() {
        if (five != null) five.onUnlinked();
        desk.stopRing();
        desk.stopWatchers();
        desk.sendLine.shutdown();
        if (leave != null) leave.stop();
        reconnect.unregister();
        if (batteryWatch != null) {
            try {
                unregisterReceiver(batteryWatch);
            } catch (Exception ignored) {
            }
            batteryWatch = null;
        }
        main.removeCallbacksAndMessages(null);
        linkState.stop();
        generation.incrementAndGet();
        if (running == this) running = null;
        closeSocket();
        reconnect.stop();
        outbox.close();
        super.onDestroy();
    }

    void connect(String host, int port, String pin) {
        String extra = Prefs.open(this).getString("hosts", "");
        String first;
        synchronized (pendingHosts) {
            pendingHosts.clear();
            pendingHosts.addAll(Features.addressOrder(host, extra));
            first = pendingHosts.isEmpty() ? (host == null ? "" : host.trim()) : pendingHosts.remove(0);
        }
        openAttempt(first, port, pin);
    }

    private void openAttempt(String host, int port, String pin) {
        final String address = host == null ? "" : host.trim();
        final String code = pin == null ? "" : pin.trim();
        lastHost = address;
        lastPort = port;
        final int gen = generation.incrementAndGet();
        Attempt previous = attempt;
        attempt = null;
        if (previous != null) previous.close();
        linkState.begin();
        connectAttempt += 1;
        LinkLog.i("connect host=" + address + " port=" + port + " attempt=" + connectAttempt + " result=start");
        Attempt mine = new Attempt(gen);
        attempt = mine;
        Thread thread = new Thread(() -> runConnect(mine, address, port, code), "bridgelink-conn-" + gen);
        thread.start();
    }

    private void runConnect(Attempt mine, String address, int port, String code) {
        if (mine.closed || generation.get() != mine.gen) return;
        markUnpaired();
        SharedPreferences prefs = Prefs.open(this);
        String savedToken = prefs.getString("token", "");
        String pinned = prefs.getString("fp", "");
        boolean tokenReady = savedToken != null && savedToken.length() >= 16 && pinned != null && !pinned.isEmpty();
        boolean qrReady = code.length() == 6 && pinned != null && !pinned.isEmpty();
        boolean sasReady = pinned == null || pinned.isEmpty();
        if (address.isEmpty() || !(tokenReady || qrReady || sasReady)) {
            linkState.failFatal("Scan the Mac code, or enter the Mac address and confirm the match code.");
            publish(linkState.fatal, null);
            return;
        }
        publish("Connecting to " + address + "…", null);
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[]{new PinningTrust(this)}, null);
            SSLSocket next = (SSLSocket) context.getSocketFactory().createSocket();
            mine.socket = next;
            next.connect(new InetSocketAddress(address, port), 8000);
            next.setTcpNoDelay(true);
            next.startHandshake();
            if (mine.closed || generation.get() != mine.gen) {
                next.close();
                return;
            }
            String seen = PinningTrust.fingerprint((X509Certificate) next.getSession().getPeerCertificates()[0]);
            sessionFp = seen;
            matchCode = "";
            macCommit = "";
            String book = prefs.getString("macTokens", "");
            app.bridgelink.android.protocol.MacSwitch choice =
                    app.bridgelink.android.protocol.MacSwitch.choose(pinned, savedToken, book, seen);
            if (choice.switched) {
                pinned = choice.fingerprint;
                savedToken = choice.token;
                prefs.edit().putString("fp", pinned).putString("token", savedToken).commit();
            }
            byte[] nonceRaw = new byte[16];
            new SecureRandom().nextBytes(nonceRaw);
            StringBuilder nonce = new StringBuilder(nonceRaw.length * 2);
            for (byte value : nonceRaw) nonce.append(String.format("%02x", value));
            sasPhoneNonce = nonce.toString();
            HelloPlan plan = HelloPlan.decide(Build.MODEL, code, PairGate.helloToken(pinned, savedToken, seen), pinned, seen, nonce.toString());
            if (plan.kind != null) {
                next.close();
                linkState.failFatal(plan.fatal);
                publish(plan.fatal, null);
                return;
            }
            String repair = app.bridgelink.android.protocol.LegacyPair.repair(
                    prefs, plan.payload, app.bridgelink.android.protocol.MacBook.known(book, seen));
            if (repair != null) {
                next.close();
                linkState.failFatal(repair);
                publish(repair, null);
                return;
            }
            pairPath = app.bridgelink.android.protocol.PairPath.fromHello(
                    plan.payload, app.bridgelink.android.protocol.MacBook.known(book, seen));
            mine.channel = new FrameChannel(next);
            if (mine.closed || generation.get() != mine.gen) {
                mine.close();
                return;
            }
            mine.helloWithToken = tokenReady && !plan.payload.has("proof");
            writeEnvelope(Envelope.make("hello", "android", plan.payload));
            Frame.Parser parser = new Frame.Parser();
            byte[] buffer = new byte[8192];
            int count;
            // Only bytes that came back after our hello count as an answer from the Mac.
            while (!mine.closed && generation.get() == mine.gen && (count = next.getInputStream().read(buffer)) >= 0) {
                if (count == 0) continue;
                byte[] chunk = java.util.Arrays.copyOf(buffer, count);
                for (Frame frame : parser.push(chunk)) {
                    lastRx = System.currentTimeMillis();
                    mine.answered = true;
                    if (frame.type == Frame.JSON) {
                        onLine(new String(frame.payload, StandardCharsets.UTF_8));
                    }
                }
            }
        } catch (Exception error) {
            if (generation.get() == mine.gen && linkState.phase != LinkState.Phase.FATAL) {
                LinkFailure.Kind kind = LinkFailure.classify(error);
                String next = "";
                synchronized (pendingHosts) {
                    if (!kind.fatal && !pendingHosts.isEmpty() && !paired) next = pendingHosts.remove(0);
                }
                if (!next.isEmpty()) {
                    mine.hopTo = next;
                    publish("Could not reach " + address + ". Trying the next Mac address.", null);
                } else {
                    String message = SleepCopy.useAsleepText(macAsleep, tokenReady, kind)
                            ? SleepCopy.ASLEEP
                            : LinkFailure.message(kind);
                    LinkLog.i("connect host=" + address + " port=" + port + " attempt=" + connectAttempt + " result=" + kind.name().toLowerCase(java.util.Locale.US));
                    if (kind.fatal) {
                        linkState.failFatal(message);
                        if (kind == LinkFailure.Kind.TOKEN_REJECTED) {
                            Prefs.open(this).edit().remove("token").apply();
                        }
                        publish(message, null);
                    } else {
                        linkState.retryable(message);
                        publish(message, null);
                    }
                }
            }
        } finally {
            main.removeCallbacks(heartbeat);
            boolean userStopped = mine.closed || generation.get() != mine.gen;
            if (userStopped) {
                silentRetry.reset();
            } else {
                silentRetry.ended(mine.helloWithToken, mine.answered, paired);
            }
            String liveToken = Prefs.open(this).getString("token", "");
            boolean tokenSaved = liveToken != null && liveToken.length() >= 16;
            mine.close();
            if (attempt == mine) {
                attempt = null;
                markUnpaired();
                // The match code belonged to this link. It is not on screen any more.
                matchCode = "";
                String next = mine.hopTo;
                if (next != null && !next.isEmpty()) {
                    final int stamp = generation.get();
                    main.post(() -> {
                        if (generation.get() != stamp) return;
                        openAttempt(next, port, code);
                    });
                } else if (linkState.holding(System.currentTimeMillis()) && !address.isEmpty()) {
                    long delay = Math.max(0, linkState.holdUntil - System.currentTimeMillis());
                    publish("Another phone is connected. This phone will wait 5 minutes.", null);
                    scheduleConnect(address, port, code, delay);
                } else if (linkState.afterClose(userStopped, tokenSaved) && !address.isEmpty()) {
                    long delay = connectPace.fail();
                    // The Mac stayed silent a few times: say what to check, but keep trying.
                    publish(silentRetry.showHint() ? app.bridgelink.android.protocol.SilentRetry.HINT : "Reconnecting…", null);
                    if (BrowseAgain.shouldBrowse(linkState.attempt)) reconnect.browseSaved();
                    reconnect.keepBrowsing();
                    scheduleConnect(address, port, code, delay);
                } else if (!userStopped && linkState.phase != LinkState.Phase.FATAL) {
                    publish("Disconnected", null);
                }
            }
        }
    }

    /** A newer connect (for example a browsed port) cancels this wait. */
    private void scheduleConnect(String address, int port, String code, long delay) {
        final int stamp = generation.get();
        main.postDelayed(() -> {
            if (generation.get() != stamp) return;
            connect(address, port, code);
        }, delay);
    }

    private void onLine(String line) {
        receive.onLine(line);
    }

    void dropFolderAck(String id) {
        if (id == null || id.isEmpty()) return;
        fileHave.remove(id);
        ackFresh.remove(id);
    }

    void acceptFileHave(String id, long offset) {
        if (id == null || id.isEmpty() || offset < 0) return;
        fileHave.put(id, offset);
        ackFresh.add(id);
    }

    void markUnpaired() {
        paired = false;
        if (five != null) five.onUnlinked();
        if (desk != null) desk.syncCalls();
    }

    private void forgetMac() {
        try {
            JsonObject payload = new JsonObject();
            String id = Prefs.open(this).getString("deviceId", "");
            payload.addProperty("deviceId", id == null ? "" : id);
            writeEnvelope(Envelope.make("forget", "android", payload));
        } catch (Exception ignored) {
        }
        SharedPreferences prefs = Prefs.open(this);
        String fp = prefs.getString("fp", "");
        if (fp == null || fp.isEmpty()) fp = sessionFp == null ? "" : sessionFp;
        String macs = MacList.removeHost(prefs.getString("macs", "[]"), lastHost);
        String tokens = app.bridgelink.android.protocol.MacSwitch.forget(prefs.getString("macTokens", ""), fp);
        prefs.edit().remove("token").remove("fp").remove("pendingFp").remove("deviceId").remove("pin")
                .putString("macTokens", tokens)
                .putString("macs", macs).commit();
        linkState.stop();
        generation.incrementAndGet();
        closeSocket();
        markUnpaired();
        if (desk != null) desk.syncCalls();
        publish("Forgot this Mac", null);
    }

    private void confirmSas() {
        if (matchCode == null || matchCode.isEmpty()) {
            publish("Wait until both screens show a code.", null);
            return;
        }
        String own = app.bridgelink.android.protocol.Sas.code(sessionFp, sasPhoneNonce, sasMacNonce);
        if (!own.equals(matchCode)) {
            publish("The Mac code did not match. Connect again.", null);
            return;
        }
        pairPath = app.bridgelink.android.protocol.PairPath.Kind.SAS_CONFIRMED;
        try {
            JsonObject payload = new JsonObject();
            payload.addProperty("code", matchCode);
            writeEnvelope(Envelope.make("sas_confirm", "android", payload));
            publish("Waiting for the Mac to confirm the same code.", null);
        } catch (Exception error) {
            publish("Could not confirm. Connect again.", null);
        }
    }

    /**
     * Commands the phone screen sends that PhoneFive handles itself. folder_root reloads the folder you
     * just picked. Before 1.3.2 it was missing here, so it went to the Mac as an unknown message and the
     * phone kept syncing its old hidden folder.
     */
    static boolean fiveKind(String kind) {
        return "pointer".equals(kind) || "sms_push".equals(kind) || "folder_sync".equals(kind)
                || "folder_pause".equals(kind) || "folder_root".equals(kind) || "wifi".equals(kind)
                || "input_on".equals(kind) || "input_ask".equals(kind);
    }

    public void send(String kind, String body) {
        outbox.submit(() -> {
            if (!paired) {
                publish("Connect and pair before sending", null);
                return;
            }
            try {
                JsonObject payload = new JsonObject();
                String text = body == null ? "" : body;
                if ("clipboard".equals(kind)) {
                    desk.sendClipboardText(text);
                    return;
                }
                if ("media".equals(kind)) {
                    String[] watch = MediaWatch.command(text);
                    String[] parts = watch != null ? watch : StageFour.splitCommand(text);
                    if (parts == null) {
                        publish("That media button is not supported", null);
                        return;
                    }
                    payload.addProperty("action", parts[0]);
                    payload.addProperty("volume", parts[1]);
                    writeEnvelope(Envelope.make("media", "android", payload));
                    if (watch == null) publish("Sent a media command", null);
                    return;
                }
                if ("lock".equals(kind)) {
                    if (!StageFour.lockRequest(text.isEmpty() ? "away" : text)) {
                        publish("This phone never unlocks the Mac", null);
                        return;
                    }
                    payload.addProperty("reason", "away");
                    writeEnvelope(Envelope.make("lock", "android", payload));
                    publish("Asked the Mac to lock", null);
                    return;
                }
                if ("lock_setup".equals(kind)) {
                    if (StageFour.parseSetup(text) == null) {
                        publish("Lock settings were not understood", null);
                        return;
                    }
                    payload.addProperty("body", text);
                    writeEnvelope(Envelope.make("lock_setup", "android", payload));
                    publish("Sent lock settings", null);
                    return;
                }
                if (five != null && fiveKind(kind)) {
                    five.command(kind, text);
                    return;
                }
                if (six != null && six.known(kind)) {
                    six.command(kind, text);
                    return;
                }
                payload.addProperty("body", text);
                writeEnvelope(Envelope.make(kind == null ? "text" : kind, "android", payload));
                if ("text".equals(kind) || kind == null) {
                    HistoryDatabase.record(this, "text", "out", text, text, text.length(), "done");
                } else if ("link".equals(kind)) {
                    HistoryDatabase.record(this, "link", "out", text, text, 0, "done");
                }
                if (!"ping".equals(kind)) {
                    publish("Sent", body == null || body.isEmpty() ? kind : "Sent");
                }
            } catch (Exception error) {
                publish("Send failed. Try again.", null);
            }
        });
    }


    private static String safe(String value) {
        return value == null ? "" : value;
    }


    void writeEnvelope(Envelope envelope) throws Exception {
        writeRaw(Frame.encode(Frame.JSON, envelope.toJsonString().getBytes(StandardCharsets.UTF_8)));
    }

    void writeRaw(byte[] framed) throws Exception {
        Attempt current = attempt;
        if (current != null && current.channel != null && !current.closed) {
            current.channel.write(framed);
            return;
        }
        throw new IOException("not connected");
    }

    public static Runnable keyRequester() {
        return needKey;
    }

    public static void onNeedKey(Runnable ask) {
        needKey = ask;
    }

    public static void sendRaw(byte[] framed) {
        LinkCore live = running;
        if (live == null || framed == null) return;
        MediaQueue.Result result = live.media.offer(framed, MediaQueue.keyFrame(framed));
        if (result.askKey) {
            Runnable ask = needKey;
            if (ask != null) {
                try {
                    ask.run();
                } catch (RuntimeException ignored) {
                }
            }
        }
        if (result.kept) live.pumpMedia();
    }

    private void pumpMedia() {
        if (!mediaPumping.compareAndSet(false, true)) return;
        outbox.submit(() -> {
            try {
                byte[] next;
                while ((next = media.poll()) != null) {
                    try {
                        writeRaw(next);
                    } catch (Exception error) {
                        media.clear();
                        publish("The picture could not be sent.", null);
                        try {
                            com.google.gson.JsonObject payload = new com.google.gson.JsonObject();
                            payload.addProperty("body", "The picture could not be sent.");
                            writeEnvelope(Envelope.make("mirror_error", "android", payload));
                        } catch (Exception ignored) {
                        }
                        break;
                    }
                }
            } finally {
                mediaPumping.set(false);
                if (media.size() > 0) pumpMedia();
            }
        });
    }

    public static void postStatus(String line) {
        LinkCore live = running;
        if (live != null && line != null) live.publish(line, null);
    }

    void closeSocket() {
        Attempt current = attempt;
        if (current != null) current.close();
    }


    void publish(String status, String line) {
        publish(status, line, null);
    }

    void publish(String status, String line, String transfer) {
        String title = paired ? "Connected to the Mac" : "BridgeLink";
        if (status != null) {
            manager().notify(NOTE_ID, note(title, status));
        }
        Intent event = new Intent(EVENT);
        event.setPackage(getPackageName());
        event.putExtra(EXTRA_LINKED, paired);
        event.putExtra(EXTRA_PHASE, linkState.phase.name());
        String code = matchCode;
        event.putExtra(EXTRA_MATCH, app.bridgelink.android.protocol.MatchShown.on(code, paired));
        if (status != null) event.putExtra(EXTRA_STATUS, status);
        if (line != null) event.putExtra(EXTRA_LINE, line);
        if (transfer != null) event.putExtra(EXTRA_TRANSFER, transfer);
        sendBroadcast(event);
    }

    static boolean linked() {
        LinkCore live = running;
        return live != null && live.paired;
    }

    /** IDLE when the service is not running (for example after the app was swiped away). */
    static String phaseName() {
        LinkCore live = running;
        return live == null ? "IDLE" : live.linkState.phase.name();
    }

    private void startInForeground(String text) {
        Notification notification = note("BridgeLink", text);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } else {
            startForeground(NOTE_ID, notification);
        }
    }

    private Notification note(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE);
        Intent clip = new Intent(this, ClipSendActivity.class);
        clip.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent clipPending = PendingIntent.getActivity(
                this, 6, clip, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pending)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Send clipboard", clipPending).build())
                .build();
    }

    NotificationManager manager() {
        return (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    }

    /** One connection attempt. Its threads own the socket. close() does not wait for a write. */
    private static final class Attempt {
        final int gen;
        volatile SSLSocket socket;
        volatile FrameChannel channel;
        volatile boolean closed;
        volatile String hopTo;
        volatile boolean helloWithToken;
        volatile boolean answered;

        Attempt(int gen) {
            this.gen = gen;
        }

        void close() {
            closed = true;
            FrameChannel current = channel;
            if (current != null) {
                current.close();
                return;
            }
            SSLSocket open = socket;
            if (open == null) return;
            Thread closer = new Thread(() -> {
                try {
                    open.close();
                } catch (Exception ignored) {
                }
            }, "bridgelink-close");
            closer.setDaemon(true);
            closer.start();
        }
    }
}
