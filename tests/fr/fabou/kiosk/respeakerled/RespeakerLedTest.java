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
        entities();
        System.out.println("RespeakerLedTest ok");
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
