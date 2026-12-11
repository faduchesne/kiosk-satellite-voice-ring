// SPDX-License-Identifier: Apache-2.0
package fr.fabou.kiosk.respeakerled;

import android.content.Context;

import java.util.Locale;

/**
 * Everything the plugin says at run time (status line in the plugin subpage), in English, French and Spanish.
 * The language is the one the kiosk runs in; any other language falls back to English.
 *
 * Plugin SDK 1 has no translated manifest, so the text of the settings page is fixed when the plugin is built
 * (see locales/ and build-lang.sh). Only these messages follow the kiosk's language while it runs.
 */
final class Msg {
    static final String NO_VOICE_STATE = "no_voice_state";
    static final String NO_CONTEXT = "no_context";
    static final String WAITING = "waiting";
    static final String NO_USB_HOST = "no_usb_host";
    static final String USB_DENIED = "usb_denied";
    static final String NOT_FOUND = "not_found";
    static final String ALLOW_USB = "allow_usb";
    static final String OPEN_FAILED = "open_failed";
    static final String CONNECTED = "connected";
    static final String GAINS_FAILED = "gains_failed";
    static final String LED_FAILED = "led_failed";
    static final String ERROR = "error";
    static final String SWITCH_NAME = "switch_name";
    static final String SELECT_NAME = "select_name";

    /**
     * The languages, in the order of the columns of TABLE, of the rows of EFFECTS and of LEAVE_AS_IS.
     * To add a language, add its code here and one entry in each of those three tables, then its manifest
     * (see "Ajouter une langue" in the README).
     */
    static final String[] LANGUAGES = {"en", "fr", "es"};

    /** Effect names in the order off, breathing, solid, rainbow. Must match locales/gen_manifests.py. */
    private static final String[][] EFFECTS = {
        {"Off", "Breathing", "Solid", "Rainbow"},
        {"Éteint", "Respiration", "Fixe", "Arc-en-ciel"},
        {"Apagado", "Respiración", "Fijo", "Arcoíris"},
    };

    /** The "leave the LEDs as they are" choice of the "when the plugin stops" setting, in lower case. */
    private static final String[] LEAVE_AS_IS = {
        "leave them as they are", "les laisser telles quelles", "dejarlos como están",
    };

    private static final String[][] TABLE = {
        // key, then one text per language, in the order of LANGUAGES
        {NO_VOICE_STATE,
            "This version of Kiosk Satellite does not provide voice.state",
            "Cette version de Kiosk Satellite ne fournit pas voice.state",
            "Esta versión de Kiosk Satellite no ofrece voice.state"},
        {NO_CONTEXT,
            "Could not get the Android context: %s",
            "Impossible d'obtenir le contexte Android : %s",
            "No se pudo obtener el contexto de Android: %s"},
        {WAITING,
            "Waiting for the tablet and the reSpeaker",
            "En attente de la tablette et du reSpeaker",
            "Esperando la tableta y el reSpeaker"},
        {NO_USB_HOST,
            "This device has no USB host port",
            "Cet appareil n'a pas de port USB hôte",
            "Este dispositivo no tiene puerto USB host"},
        {USB_DENIED,
            "USB permission denied: unplug and replug the reSpeaker to ask again",
            "Autorisation USB refusée : débranche puis rebranche le reSpeaker pour la redemander",
            "Permiso USB denegado: desconecta y vuelve a conectar el reSpeaker para pedirlo de nuevo"},
        {NOT_FOUND,
            "reSpeaker XVF3800 not found (USB 2886:001a)",
            "reSpeaker XVF3800 introuvable (USB 2886:001a)",
            "reSpeaker XVF3800 no encontrado (USB 2886:001a)"},
        {ALLOW_USB,
            "Allow USB access to the reSpeaker on the tablet (tick \"Always\")",
            "Autorise l'accès USB au reSpeaker sur la tablette (coche « Toujours »)",
            "Permite el acceso USB al reSpeaker en la tableta (marca «Siempre»)"},
        {OPEN_FAILED,
            "Could not open the reSpeaker",
            "Impossible d'ouvrir le reSpeaker",
            "No se pudo abrir el reSpeaker"},
        {CONNECTED,
            "reSpeaker connected",
            "reSpeaker connecté",
            "reSpeaker conectado"},
        {GAINS_FAILED,
            "Could not send the audio levels to the reSpeaker",
            "Échec d'envoi des gains au reSpeaker",
            "No se pudieron enviar los niveles de audio al reSpeaker"},
        {LED_FAILED,
            "USB send to the reSpeaker failed, trying again at the next state change",
            "Échec d'envoi USB au reSpeaker, nouvelle tentative au prochain changement d'état",
            "Falló el envío USB al reSpeaker, se reintentará en el próximo cambio de estado"},
        {ERROR,
            "Error: %s",
            "Erreur : %s",
            "Error: %s"},
        {SWITCH_NAME, "LEDs", "LEDs", "LEDs"},
        {SELECT_NAME,
            "LED effect (idle)",
            "Effet des LEDs (repos)",
            "Efecto de los LEDs (reposo)"},
    };

    private Msg() {}

    /** Position of a language in LANGUAGES, 0 (English) for any other. */
    static int indexOf(String language) {
        for (int i = 0; i < LANGUAGES.length; i++) {
            if (LANGUAGES[i].equals(language)) return i;
        }
        return 0;
    }

    static String[] effectLabels(String language) {
        return EFFECTS[indexOf(language)].clone();
    }

    static boolean isLeaveAsIs(String label) {
        String wanted = label.trim().toLowerCase(Locale.ROOT);
        for (String known : LEAVE_AS_IS) {
            if (known.equals(wanted)) return true;
        }
        return false;
    }

    /** Throws when a table does not have one entry per language. Run by the tests. */
    static void checkTables() {
        if (EFFECTS.length != LANGUAGES.length || LEAVE_AS_IS.length != LANGUAGES.length) {
            throw new IllegalStateException("EFFECTS and LEAVE_AS_IS need one entry per language");
        }
        for (String[] row : EFFECTS) {
            if (row.length != 4) throw new IllegalStateException("four effect names per language");
        }
        for (String[] row : TABLE) {
            if (row.length != LANGUAGES.length + 1) throw new IllegalStateException("incomplete row: " + row[0]);
            for (String text : row) {
                if (text == null || text.isEmpty()) throw new IllegalStateException("empty text in row: " + row[0]);
            }
        }
    }

    /** "fr", "es" or "en": the language of the context's configuration, else of the process. */
    static String language(Context context) {
        String tag = null;
        try {
            if (context != null) {
                android.content.res.Configuration config = context.getResources().getConfiguration();
                if (config.getLocales().size() > 0) tag = config.getLocales().get(0).getLanguage();
            }
        } catch (RuntimeException ignored) {
            // Fall through to the process locale.
        }
        if (tag == null || tag.isEmpty()) tag = Locale.getDefault().getLanguage();
        for (String known : LANGUAGES) {
            if (known.equals(tag)) return tag;
        }
        return LANGUAGES[0];
    }

    static String get(String language, String key, Object... args) {
        int column = indexOf(language) + 1;
        for (String[] row : TABLE) {
            if (row[0].equals(key)) {
                String text = row[column];
                return args.length == 0 ? text : String.format(Locale.ROOT, text, args);
            }
        }
        return key;
    }
}
