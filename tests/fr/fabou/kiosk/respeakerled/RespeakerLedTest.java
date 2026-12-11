// SPDX-License-Identifier: Apache-2.0
package fr.fabou.kiosk.respeakerled;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import me.jxl.kiosk.plugins.OverlayFactory;
import me.jxl.kiosk.plugins.OverlaySpec;
import me.jxl.kiosk.plugins.PluginHost;

/** Exercises the plugin without a device or a microphone. Run with assertions on (java -ea). */
public final class RespeakerLedTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ENGLISH);
        Msg.checkTables();
        messages();
        effects();
        night();
        timers();
        gainReadback();
        timerFallback();
        entities();
        System.out.println("RespeakerLedTest ok");
    }

    private static void gainReadback() {
        // 45.0f = 0x42340000, little endian after a zero status byte
        byte[] ok = {0, 0x00, 0x00, 0x34, 0x42};
        Float v = RespeakerLedPlugin.floatFromReply(ok, 5);
        check(v != null && v == 45.0f, "reads 45.0 back");
        byte[] busy = {64, 0x00, 0x00, 0x34, 0x42};
        check(RespeakerLedPlugin.floatFromReply(busy, 5) == null, "a non-zero status is not a value");
        check(RespeakerLedPlugin.floatFromReply(ok, 3) == null, "a short reply is not a value");
        check(RespeakerLedPlugin.sameGain(45.0f, 45.0f), "same value kept");
        check(!RespeakerLedPlugin.sameGain(45.0f, 90.0f), "factory value means not kept");
        check(!RespeakerLedPlugin.sameGain(45.0f, null), "no answer means not kept");
        check(RespeakerLedPlugin.sameGain(1.0f, 1.001f), "float rounding tolerated");
        check(RespeakerLedPlugin.agcMaxGain(64) == 64.0f, "AGC max default");
        check(RespeakerLedPlugin.agcMaxGain(0) == 1.0f, "AGC max never below 1");
        check(RespeakerLedPlugin.agcMaxGain(5000) == 1000.0f, "AGC max never above 1000");
        check("45.0".equals(RespeakerLedPlugin.parseValue('f', ok)), "float value text");
        byte[] one = {0, 1, 0, 0, 0};
        check("1".equals(RespeakerLedPlugin.parseValue('i', one)), "int32 value text");
        byte[] pair = {0, 7, 3};
        check("7/3".equals(RespeakerLedPlugin.parseValue('b', pair)), "two bytes value text");
        byte[] neg = {0, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
        check("-1".equals(RespeakerLedPlugin.parseValue('i', neg)), "int32 is signed");
    }

    private static void timerFallback() {
        RespeakerLedPlugin.TimerView most = new RespeakerLedPlugin.TimerView(false, false, 0.8);
        int[] g = RespeakerLedPlugin.timerFallback(most, true, 0xFFA500, 0xFF0000, 128, false);
        check(g[0] == 3 && g[1] == 0x00FF00 && g[2] == 128, "more than half left: green, full brightness");
        RespeakerLedPlugin.TimerView half = new RespeakerLedPlugin.TimerView(false, false, 0.5);
        check(RespeakerLedPlugin.timerFallback(half, true, 0xFFA500, 0xFF0000, 128, false)[1] == 0xFFA500, "half left: timer color");
        RespeakerLedPlugin.TimerView low = new RespeakerLedPlugin.TimerView(false, false, 0.15);
        check(RespeakerLedPlugin.timerFallback(low, true, 0xFFA500, 0xFF0000, 128, false)[1] == 0xFF0000, "under a fifth: ringing color");
        RespeakerLedPlugin.TimerView last = new RespeakerLedPlugin.TimerView(false, false, 0.03);
        check(RespeakerLedPlugin.timerFallback(last, true, 0xFFA500, 0xFF0000, 128, false)[0] == 3, "last seconds, blink on");
        check(RespeakerLedPlugin.timerFallback(last, false, 0xFFA500, 0xFF0000, 128, false)[0] == 0, "last seconds, blink off");
        RespeakerLedPlugin.TimerView paused = new RespeakerLedPlugin.TimerView(false, true, 1.0);
        int[] p = RespeakerLedPlugin.timerFallback(paused, true, 0xFFA500, 0xFF0000, 128, false);
        check(p[0] == 3 && p[1] != 0x00FF00 && p[1] != 0 && p[2] == 128, "paused: dimmed color");
        RespeakerLedPlugin.TimerView done = new RespeakerLedPlugin.TimerView(true, false, 0);
        int[] on = RespeakerLedPlugin.timerFallback(done, true, 0xFFA500, 0xFF0000, 128, false);
        int[] off = RespeakerLedPlugin.timerFallback(done, false, 0xFFA500, 0xFF0000, 128, false);
        check(on[0] == 3 && on[1] == 0xFF0000 && off[0] == 0, "ringing blinks done color and off");
        check(RespeakerLedPlugin.timerFallback(most, true, 0xFFA500, 0xFF0000, 128, true)[1] == 0x00FF00, "swap keeps green");
        check(RespeakerLedPlugin.timerFallback(half, true, 0xFFA500, 0xFF0000, 128, true)[1] == 0x00A5FF, "swap red and blue");
        byte[] v = {0, 2, 0, 7};
        check("2.0.7".equals(RespeakerLedPlugin.parseValue('v', v)), "firmware version text");
    }

    private static void messages() {
        check("reSpeaker connected".equals(Msg.get("en", Msg.CONNECTED)), "en");
        check("reSpeaker connecté".equals(Msg.get("fr", Msg.CONNECTED)), "fr");
        check("reSpeaker conectado".equals(Msg.get("es", Msg.CONNECTED)), "es");
        check("reSpeaker connected".equals(Msg.get("xx", Msg.CONNECTED)), "any other language falls back to English");
        check(Msg.get("fr", Msg.NO_CONTEXT, "x").endsWith(": x"), "argument");
        check("en".equals(Msg.language(null)), "default language is the process locale");
    }

    private static void effects() {
        // Labels are listed as off, breathing, solid, rainbow. The microphone's codes are 0, 1, 3 and 2.
        int[] codes = {0, 1, 3, 2};
        for (String lang : Msg.LANGUAGES) {
            String[] labels = Msg.effectLabels(lang);
            check(labels.length == 4, lang + " has four effects");
            for (int i = 0; i < labels.length; i++) {
                check(RespeakerLedPlugin.effectFromLabel(labels[i]) == codes[i], lang + " " + labels[i]);
                check(RespeakerLedPlugin.effectIndex(labels[i]) == i, lang + " index " + labels[i]);
            }
        }
        check(RespeakerLedPlugin.effectFromLabel("something else") == 0, "unknown means off");
        check(RespeakerLedPlugin.isLeaveAsIs("Les laisser telles quelles"), "leave fr");
        check(RespeakerLedPlugin.isLeaveAsIs("Leave them as they are"), "leave en");
        check(!RespeakerLedPlugin.isLeaveAsIs("Turn the LEDs off"), "turn off is not leave");
    }

    private static Map<String, Object> timer(boolean active, boolean finished, double remaining, double duration, Long endsAt) {
        Map<String, Object> t = new HashMap<>();
        t.put("active", active);
        t.put("finished", finished);
        t.put("remaining", remaining);
        t.put("duration", duration);
        t.put("endsAt", endsAt);
        return t;
    }

    private static int lit(int[] ring) {
        int n = 0;
        for (int c : ring) if (c != 0) n++;
        return n;
    }

    private static void timers() {
        long now = 1_000_000L;
        List<Map<?, ?>> list = new ArrayList<>();
        check(RespeakerLedPlugin.pickTimer(list, now) == null, "no timer");

        // 300 s timer with 150 s left: half the ring.
        list.add(timer(true, false, 150, 300, now + 150_000L));
        RespeakerLedPlugin.TimerView v = RespeakerLedPlugin.pickTimer(list, now);
        check(v != null && !v.finished && !v.paused && Math.abs(v.fraction - 0.5) < 1e-9, "half left");
        int[] ring = RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 0, false);
        check(ring.length == 12 && lit(ring) == 6, "six LEDs lit");
        check(ring[0] == 0xFFA500 && ring[5] == 0xFFA500 && ring[6] == 0, "arc starts at LED 0");

        // Time passes with no event: 20 s left of 300 is 7 percent, so one LED. Never fewer while it runs.
        v = RespeakerLedPlugin.pickTimer(list, now + 130_000L);
        check(lit(RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 0, false)) == 1, "one LED");
        v = RespeakerLedPlugin.pickTimer(list, now + 150_000L);
        check(lit(RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 0, false)) == 1, "never none while running");
        v = RespeakerLedPlugin.pickTimer(list, now);
        check(lit(RespeakerLedPlugin.ringColors(RespeakerLedPlugin.pickTimer(
                Collections.<Map<?, ?>>singletonList(timer(true, false, 300, 300, now + 300_000L)), now),
                false, 0xFFA500, 0xFF0000, 0, false)) == 12, "full ring at the start");

        // The arc turns round the ring.
        ring = RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 9, false);
        check(ring[9] != 0 && ring[10] != 0 && ring[11] != 0 && ring[0] != 0 && ring[1] != 0 && ring[2] != 0
                && ring[3] == 0 && ring[8] == 0, "offset 9 wraps round");

        // The timer that ends first wins.
        list.add(timer(true, false, 60, 600, now + 60_000L));
        v = RespeakerLedPlugin.pickTimer(list, now);
        check(Math.abs(v.fraction - 0.1) < 1e-9, "earliest end");

        // Paused: dimmed arc, from the time left it reports.
        List<Map<?, ?>> paused = new ArrayList<>();
        paused.add(timer(false, false, 100, 400, null));
        v = RespeakerLedPlugin.pickTimer(paused, now);
        check(v != null && v.paused && Math.abs(v.fraction - 0.25) < 1e-9, "paused 25 percent");
        ring = RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 0, false);
        check(lit(ring) == 3, "paused arc");
        check(ring[0] != 0xFFA500 && ((ring[0] >> 16) & 0xFF) < 0x90, "paused is dimmer");

        // Ringing: the whole ring blinks, and wins over everything else.
        list.add(timer(false, true, 0, 0, null));
        v = RespeakerLedPlugin.pickTimer(list, now);
        check(v.finished, "ringing first");
        check(lit(RespeakerLedPlugin.ringColors(v, true, 0xFFA500, 0xFF0000, 0, false)) == 12, "blink on");
        check(lit(RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 0, false)) == 0, "blink off");

        // Red and blue swapped when asked, and a color byte order the microphone reads as before.
        ring = RespeakerLedPlugin.ringColors(RespeakerLedPlugin.pickTimer(
                Collections.<Map<?, ?>>singletonList(timer(true, false, 300, 300, now + 300_000L)), now),
                false, 0xFF0000, 0x00FF00, 0, true);
        check(ring[0] == 0x0000FF, "swapped");
        byte[] bytes = RespeakerLedPlugin.ringBytes(ring);
        check(bytes.length == 48 && bytes[0] == (byte) 0xFF && bytes[1] == 0 && bytes[2] == 0 && bytes[3] == 0, "48 bytes, little endian");

        // No duration reported: nothing to divide by, one LED rather than a crash.
        v = RespeakerLedPlugin.pickTimer(Collections.<Map<?, ?>>singletonList(timer(true, false, 10, 0, now + 10_000L)), now);
        check(v != null && lit(RespeakerLedPlugin.ringColors(v, false, 0xFFA500, 0xFF0000, 0, false)) == 1, "zero duration");
    }

    private static void night() {
        check(RespeakerLedPlugin.minutesOfDay("23:00", -1) == 23 * 60, "23:00");
        check(RespeakerLedPlugin.minutesOfDay("7:5", -1) == 7 * 60 + 5, "7:5");
        check(RespeakerLedPlugin.minutesOfDay("24:00", -1) == -1, "24:00 is refused");
        check(RespeakerLedPlugin.minutesOfDay("abc", -1) == -1, "text is refused");
    }

    /** The switch and the select that Home Assistant sees, and what a change from Home Assistant saves. */
    private static void entities() throws Exception {
        final List<String> log = Collections.synchronizedList(new ArrayList<String>());
        PluginHost host = new PluginHost() {
            @Override public void showWindow(String title, String message, String buttonLabel) { }
            @Override public void hideWindow() { }
            @Override public void log(String message) { log.add("log:" + message); }
            @Override public void subscribe(String event) { }
            @Override public void status(String message, boolean error) { log.add("status:" + message); }
            @Override public void showOverlay(String key, OverlaySpec spec, OverlayFactory factory) { }
            @Override public void executeCommand(String command, Map<String, Object> arguments, CommandCallback callback) { }
            @Override public void updateSettings(Map<String, Object> values) { log.add("update:" + values); }
            @Override public void publishSwitch(String key, String name, boolean state) { log.add("switch:" + key + "=" + state); }
            @Override public void publishSelect(String key, String name, String[] options, String state) {
                log.add("select:" + key + "=" + state + "/" + options.length);
            }
        };
        RespeakerLedPlugin plugin = new RespeakerLedPlugin();
        Map<String, Object> settings = new HashMap<String, Object>();
        settings.put("idleEffect", "Fixe");   // a French manifest
        settings.put("ledsOn", Boolean.TRUE);
        plugin.start(host, settings);
        waitFor(log, "select:idle_effect=Solid/4");
        check(log.contains("switch:leds=true"), "switch published");

        Map<String, Object> off = new HashMap<String, Object>();
        off.put("on", Boolean.FALSE);
        plugin.onEvent("switch.leds", off);
        waitFor(log, "switch:leds=false");
        check(log.contains("update:{ledsOn=false}"), "switch change is saved");

        Map<String, Object> pick = new HashMap<String, Object>();
        pick.put("option", "Rainbow");
        plugin.onEvent("select.idle_effect", pick);
        waitFor(log, "select:idle_effect=Rainbow/4");
        check(log.contains("update:{idleEffect=Arc-en-ciel}"), "the effect is saved in the manifest's own language");
        plugin.stop();
    }

    private static void waitFor(List<String> log, String entry) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            if (log.contains(entry)) return;
            Thread.sleep(50);
        }
        throw new AssertionError("never logged: " + entry + " in " + log);
    }
}
