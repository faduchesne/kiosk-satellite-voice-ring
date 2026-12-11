// SPDX-License-Identifier: Apache-2.0
package fr.fabou.kiosk.respeakerled;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.app.PendingIntent;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.view.View;

import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import me.jxl.kiosk.plugins.KioskPlugin;
import me.jxl.kiosk.plugins.KsTheme;
import me.jxl.kiosk.plugins.OverlayFactory;
import me.jxl.kiosk.plugins.OverlaySpec;
import me.jxl.kiosk.plugins.PluginHost;

/**
 * Drives the LED ring of a reSpeaker XVF3800 plugged into the kiosk, following Voice Satellite's state
 * (idle, listening, processing, responding).
 *
 * USB protocol (XMOS host control, same as xvf_host.py): vendor control transfer, bmRequestType 0x40,
 * bRequest 0, wValue = command id, wIndex = resource id (20 = GPO servicer, which holds the LED commands).
 *
 * All USB work happens on one plugin-owned worker thread. Host callbacks only queue work.
 */
public final class RespeakerLedPlugin implements KioskPlugin {
    private static final int VENDOR_ID = 0x2886;
    private static final int PRODUCT_ID = 0x001A;

    private static final int RESID_GPO = 20;
    private static final int RESID_AEC = 33;
    private static final int RESID_AUDIO_MGR = 35;
    private static final int CMD_ASR_OUT_GAIN = 36;   // AEC_ASROUTGAIN, float, linear (factory 1.0)
    private static final int CMD_MIC_GAIN = 0;        // AUDIO_MGR_MIC_GAIN, float (factory 90)
    private static final int CMD_LED_EFFECT = 12;
    private static final int CMD_LED_BRIGHTNESS = 13;
    private static final int CMD_LED_COLOR = 16;

    private static final int EFFECT_OFF = 0;
    private static final int EFFECT_BREATH = 1;
    private static final int EFFECT_RAINBOW = 2;
    private static final int EFFECT_SOLID = 3;

    private static final int REQUEST_TYPE_VENDOR_OUT = 0x40;
    private static final int TRANSFER_TIMEOUT_MS = 1000;

    private static final String ACTION_PERMISSION = "fr.fabou.kiosk.respeakerled.USB_PERMISSION";
    private static final String ACTION_ATTACHED = "android.hardware.usb.action.USB_DEVICE_ATTACHED";
    private static final String ACTION_DETACHED = "android.hardware.usb.action.USB_DEVICE_DETACHED";

    private volatile PluginHost host;
    private volatile Map<String, Object> settings = new HashMap<>();
    private volatile ExecutorService worker;
    private volatile ScheduledExecutorService clock;
    private volatile boolean permissionDenied;
    private volatile String language = Msg.language(null);
    /** An event always wins over the first read of getVoiceState, which may be older (SDK doc). */
    private volatile boolean stateEventSeen;

    // The fields below are touched only on the worker thread (and in stop(), after the worker ended).
    private Context appContext;
    private UsbManager usbManager;
    private UsbDeviceConnection connection;
    private BroadcastReceiver receiver;
    private String state = "idle";
    private String lastApplied = "";
    private String lastGains = "";

    @Override
    public void start(PluginHost host, Map<String, Object> settings) {
        this.host = host;
        this.settings = new HashMap<>(settings);
        this.permissionDenied = false;
        this.stateEventSeen = false;
        this.worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "respeaker-led");
            t.setDaemon(true);
            return t;
        });

        try {
            host.subscribe("voice.state");
        } catch (RuntimeException e) {
            host.status(msg(Msg.NO_VOICE_STATE), true);
            return;
        }

        // The SDK gives a plugin no Context, but an overlay factory receives one. A 1 dp, transparent,
        // untouchable view is enough to obtain it.
        try {
            host.showOverlay("usb_context",
                    OverlaySpec.at(OverlaySpec.TOP_LEFT).size(1, 1).touchable(false).closeOnBack(false),
                    new ContextFactory());
        } catch (RuntimeException e) {
            host.status(msg(Msg.NO_CONTEXT, String.valueOf(e.getMessage())), true);
            return;
        }

        host.executeCommand("getVoiceState", Collections.<String, Object>emptyMap(), (ok, data, error) -> {
            if (ok && data instanceof Map) {
                Object s = ((Map<?, ?>) data).get("state");
                if (s instanceof String && !stateEventSeen) queueState((String) s);
            }
        });
        host.status(msg(Msg.WAITING), false);

        // Night mode changes the look at a set time, with no voice event to trigger it.
        this.clock = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "respeaker-led-clock");
            t.setDaemon(true);
            return t;
        });
        this.clock.scheduleWithFixedDelay(() -> submit(this::applyState), 30, 30, TimeUnit.SECONDS);

        submit(this::publishEntities);
    }

    @Override
    public void configure(Map<String, Object> newSettings) {
        this.settings = new HashMap<>(newSettings);
        submit(() -> {
            lastApplied = "";
            applyGains();
            applyState();
            publishEntities();
        });
    }

    @Override
    public void execute(String command, Map<String, Object> arguments) {
        // No commands declared.
    }

    @Override
    public void onEvent(String event, Map<String, Object> payload) {
        if ("ks.voice.state".equals(event)) {
            Object s = payload.get("state");
            if (s instanceof String) {
                stateEventSeen = true;
                queueState((String) s);
            }
        } else if ("switch.leds".equals(event)) {
            Object on = payload.get("on");
            if (on instanceof Boolean) {
                final boolean value = (Boolean) on;
                submit(() -> {
                    persist("ledsOn", value);
                    applyState();
                    publishEntities();
                });
            }
        } else if ("select.idle_effect".equals(event)) {
            Object option = payload.get("option");
            if (option instanceof String) {
                final String chosen = (String) option;
                submit(() -> {
                    String label = manifestEffectLabel(chosen);
                    if (label != null) persist("idleEffect", label);
                    applyState();
                    publishEntities();
                });
            }
        }
    }

    @Override
    public void stop() {
        ScheduledExecutorService c = clock;
        clock = null;
        if (c != null) c.shutdownNow();
        ExecutorService w = worker;
        worker = null;
        if (w != null) {
            w.shutdownNow();
            try {
                w.awaitTermination(1500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (receiver != null && appContext != null) {
            try {
                appContext.unregisterReceiver(receiver);
            } catch (RuntimeException ignored) {
                // Already unregistered.
            }
        }
        receiver = null;
        if (connection != null && bool("ledControl", true) && !isLeaveAsIs(str("stopBehavior", ""))) {
            write(CMD_LED_EFFECT, new byte[] {(byte) EFFECT_OFF});
        }
        closeConnection();
        appContext = null;
        usbManager = null;
    }

    // ---------------------------------------------------------------- worker plumbing

    private void submit(Runnable task) {
        ExecutorService w = worker;
        if (w == null || w.isShutdown()) return;
        try {
            w.execute(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    PluginHost h = host;
                    if (h != null) h.status(msg(Msg.ERROR, String.valueOf(e)), true);
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Stopping.
        }
    }

    private void queueState(String newState) {
        submit(() -> {
            state = newState;
            applyState();
        });
    }

    /** Keeps a change made from Home Assistant, in the plugin's saved settings and in the copy used here. */
    private void persist(String key, Object value) {
        Map<String, Object> updated = new HashMap<>(settings);
        updated.put(key, value);
        settings = updated;
        PluginHost h = host;
        if (h == null) return;
        try {
            h.updateSettings(Collections.singletonMap(key, value));
        } catch (RuntimeException first) {
            try {
                h.saveSettings(updated);
            } catch (RuntimeException second) {
                h.log("Could not save " + key + ": " + second);
            }
        }
    }

    /** The switch and the select that Home Assistant sees. Not every Kiosk Satellite build offers entities. */
    private void publishEntities() {
        PluginHost h = host;
        if (h == null) return;
        try {
            h.publishSwitch("leds", msg(Msg.SWITCH_NAME), bool("ledsOn", true));
            String[] shown = Msg.effectLabels(language);
            h.publishSelect("idle_effect", msg(Msg.SELECT_NAME), shown, shownEffect(shown));
        } catch (RuntimeException e) {
            h.log("Entities not published: " + e);
        }
    }

    /** The current idle effect as the select shows it, in the kiosk's language. */
    private String shownEffect(String[] shown) {
        int index = effectIndex(str("idleEffect", ""));
        return shown[index];
    }

    static int effectIndex(String label) {
        String wanted = label.trim().toLowerCase(Locale.ROOT);
        for (String lang : Msg.LANGUAGES) {
            String[] all = Msg.effectLabels(lang);
            for (int i = 0; i < all.length; i++) {
                if (all[i].toLowerCase(Locale.ROOT).equals(wanted)) return i;
            }
        }
        return 0;
    }

    /** The label the manifest of this build uses for the effect picked in Home Assistant. */
    private String manifestEffectLabel(String picked) {
        String wanted = picked.trim().toLowerCase(Locale.ROOT);
        int index = -1;
        for (String lang : Msg.LANGUAGES) {
            String[] all = Msg.effectLabels(lang);
            for (int i = 0; i < all.length; i++) {
                if (all[i].toLowerCase(Locale.ROOT).equals(wanted)) index = i;
            }
        }
        if (index < 0) return null;
        // The manifest's language is the one whose labels contain the saved idle effect.
        String current = str("idleEffect", "").trim().toLowerCase(Locale.ROOT);
        for (String lang : Msg.LANGUAGES) {
            for (String label : Msg.effectLabels(lang)) {
                if (label.toLowerCase(Locale.ROOT).equals(current)) return Msg.effectLabels(lang)[index];
            }
        }
        return Msg.effectLabels("en")[index];
    }

    /** True between the two night times (they may span midnight). */
    private boolean isNight() {
        if (!bool("nightMode", false)) return false;
        int start = minutesOfDay(str("nightStart", "23:00"), 23 * 60);
        int end = minutesOfDay(str("nightEnd", "07:00"), 7 * 60);
        if (start == end) return false;
        Calendar now = Calendar.getInstance();
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        return start < end ? (minute >= start && minute < end) : (minute >= start || minute < end);
    }

    static int minutesOfDay(String text, int fallback) {
        try {
            String[] parts = text.trim().split(":");
            int hour = Integer.parseInt(parts[0].trim());
            int minute = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 0;
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return fallback;
            return hour * 60 + minute;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private String msg(String key, Object... args) {
        return Msg.get(language, key, args);
    }

    private void status(String message, boolean error) {
        PluginHost h = host;
        if (h != null) h.status(message, error);
    }

    private final class ContextFactory implements OverlayFactory {
        @Override
        public View create(Context context, KsTheme theme) {
            Context app = context.getApplicationContext();
            final Context use = app != null ? app : context;
            submit(() -> init(use));
            return new View(context);
        }
    }

    // ---------------------------------------------------------------- USB

    private void init(Context context) {
        if (receiver != null) {
            connect();
            return;
        }
        appContext = context;
        language = Msg.language(context);
        usbManager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
        if (usbManager == null) {
            status(msg(Msg.NO_USB_HOST), true);
            return;
        }

        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent intent) {
                String action = intent.getAction();
                if (ACTION_PERMISSION.equals(action)) {
                    permissionDenied = !intent.getBooleanExtra("permission", false);
                    if (permissionDenied) {
                        status(msg(Msg.USB_DENIED), true);
                        return;
                    }
                } else if (ACTION_ATTACHED.equals(action)) {
                    permissionDenied = false;
                } else if (ACTION_DETACHED.equals(action)) {
                    submit(() -> {
                        closeConnection();
                        lastApplied = "";
                        lastGains = "";
                    });
                }
                submit(RespeakerLedPlugin.this::connect);
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_PERMISSION);
        filter.addAction(ACTION_ATTACHED);
        filter.addAction(ACTION_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            context.registerReceiver(receiver, filter);
        }
        connect();
    }

    private void connect() {
        if (usbManager == null || appContext == null) return;
        if (connection != null) {
            applyState();
            return;
        }
        UsbDevice found = null;
        for (UsbDevice d : usbManager.getDeviceList().values()) {
            if (d.getVendorId() == VENDOR_ID && d.getProductId() == PRODUCT_ID) {
                found = d;
                break;
            }
        }
        if (found == null) {
            status(msg(Msg.NOT_FOUND), true);
            return;
        }
        if (!usbManager.hasPermission(found)) {
            if (permissionDenied) return;
            Intent intent = new Intent(ACTION_PERMISSION).setPackage(appContext.getPackageName());
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            usbManager.requestPermission(found, PendingIntent.getBroadcast(appContext, 0, intent, flags));
            status(msg(Msg.ALLOW_USB), false);
            return;
        }
        connection = usbManager.openDevice(found);
        if (connection == null) {
            status(msg(Msg.OPEN_FAILED), true);
            return;
        }
        status(msg(Msg.CONNECTED), false);
        lastApplied = "";
        lastGains = "";
        applyGains();
        applyState();
    }

    private void closeConnection() {
        if (connection != null) {
            try {
                connection.close();
            } catch (RuntimeException ignored) {
                // Already gone.
            }
            connection = null;
        }
    }

    private boolean write(int commandId, byte[] payload) {
        return write(RESID_GPO, commandId, payload);
    }

    private boolean write(int resourceId, int commandId, byte[] payload) {
        UsbDeviceConnection c = connection;
        if (c == null) return false;
        int sent = c.controlTransfer(REQUEST_TYPE_VENDOR_OUT, 0, commandId, resourceId,
                payload, payload.length, TRANSFER_TIMEOUT_MS);
        return sent >= 0;
    }

    /** Audio levels at the source: sent when the microphone connects and whenever the settings change. */
    private void applyGains() {
        if (connection == null) return;
        float asrGain = (float) Math.max(0.05, Math.min(4.0, num("asrOutGain", 1.0)));
        float micGain = (float) Math.max(5.0, Math.min(200.0, num("micGain", 90)));
        String signature = asrGain + "|" + micGain;
        if (signature.equals(lastGains)) return;

        boolean ok = write(RESID_AEC, CMD_ASR_OUT_GAIN, leFloat(asrGain));
        ok &= write(RESID_AUDIO_MGR, CMD_MIC_GAIN, leFloat(micGain));
        if (ok) {
            lastGains = signature;
        } else {
            status(msg(Msg.GAINS_FAILED), true);
        }
    }

    private static byte[] leFloat(float value) {
        return le32(Float.floatToIntBits(value));
    }

    // ---------------------------------------------------------------- look of each state

    private void applyState() {
        if (connection == null) return;
        if (!bool("ledControl", true)) {
            // Hands off: leave the microphone's LEDs as they are. Re-sent in full once control is given back.
            lastApplied = "";
            return;
        }
        String key = "idle";
        if ("listening".equals(state) || "processing".equals(state) || "responding".equals(state)) key = state;

        int effect = effectFromLabel(str(key + "Effect", "Off"));
        boolean forcedOff = !bool("ledsOn", true) || isNight();
        if (forcedOff) effect = EFFECT_OFF;
        int color = parseColor(str(key + "Color", "#0080FF"));
        int brightness = clamp((int) Math.round(num("brightness", 128)), 1, 255);
        if (bool("swapRedBlue", false)) color = ((color & 0xFF) << 16) | (color & 0x00FF00) | ((color >> 16) & 0xFF);

        String signature = (forcedOff ? "off" : key) + "|" + effect + "|" + color + "|" + brightness;
        if (signature.equals(lastApplied)) return;

        boolean ok = write(CMD_LED_BRIGHTNESS, new byte[] {(byte) brightness});
        if (effect == EFFECT_BREATH || effect == EFFECT_SOLID) ok &= write(CMD_LED_COLOR, le32(color));
        ok &= write(CMD_LED_EFFECT, new byte[] {(byte) effect});

        if (ok) {
            lastApplied = signature;
        } else {
            status(msg(Msg.LED_FAILED), true);
            closeConnection();
            lastApplied = "";
            connect();
        }
    }

    /** The microphone's codes for off, breathing, solid and rainbow, in the order of Msg.effectLabels. */
    private static final int[] EFFECT_CODES = {EFFECT_OFF, EFFECT_BREATH, EFFECT_SOLID, EFFECT_RAINBOW};

    /** Effect labels of every manifest language are understood, so a saved choice survives a rebuild in another one. */
    static int effectFromLabel(String label) {
        return EFFECT_CODES[effectIndex(label)];
    }

    /** "Leave them as they are", in every manifest language. */
    static boolean isLeaveAsIs(String label) {
        return Msg.isLeaveAsIs(label);
    }

    private static int parseColor(String hex) {
        try {
            String h = hex.startsWith("#") ? hex.substring(1) : hex;
            return Integer.parseInt(h, 16) & 0xFFFFFF;
        } catch (RuntimeException e) {
            return 0x0080FF;
        }
    }

    private static byte[] le32(int value) {
        return new byte[] {(byte) value, (byte) (value >> 8), (byte) (value >> 16), (byte) (value >> 24)};
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private String str(String key, String fallback) {
        Object v = settings.get(key);
        return v instanceof String ? (String) v : fallback;
    }

    private double num(String key, double fallback) {
        Object v = settings.get(key);
        return v instanceof Number ? ((Number) v).doubleValue() : fallback;
    }

    private boolean bool(String key, boolean fallback) {
        Object v = settings.get(key);
        return v instanceof Boolean ? (Boolean) v : fallback;
    }
}
