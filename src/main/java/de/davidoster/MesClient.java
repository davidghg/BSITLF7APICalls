package de.davidoster;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Komplett-Client fuer die REST API des Anlagen-MES (mHubX / juwi).
 *
 * Buendelt drei Aufgaben in einer Klasse, damit man nicht zwischen mehreren
 * Dateien hin- und herspringen muss:
 *
 *   1) HTTP        : getAlarms / postAlarm / generischer get
 *   2) Parsing     : JSON-Antwort in {@link Fehler}-Objekte verwandeln
 *   3) Anzeige     : tabellarisch + ausformuliert auf der Konsole
 *
 * Die Uebersetzungstabellen (Modul-Kuerzel und Fehlermeldungen) stehen
 * weiter unten als statische Maps - dort einfach editieren, falls bei
 * eurer Anlage Module wie CR / ZW / RL eine andere Bedeutung haben.
 */
public class MesClient {

    // -------------------------------------------------------------------
    //  Konfiguration
    // -------------------------------------------------------------------

    public static final String BASE_URL    = "http://10.3.0.71:8080/mhubx-cc/module/juwi/action";
    public static final String AUTH_HEADER = "Basic dGVzdGVyOnRyYWluaW5n"; // tester:training
    public static final String SYSTEM_ID   = "cps1";
    public static final String MODULE_ID   = "BF";


    // -------------------------------------------------------------------
    //  main: Demo-Ablauf gemaess Aufgabe
    // -------------------------------------------------------------------

    public static void main(String[] args) throws Exception {

        // 1) Aktuelle Fehler der kompletten Anlage anzeigen
        System.out.println("=== Aktuelle Fehler (GET getAlarms) ===");
        Response getResp = getAlarms();
        System.out.println("HTTP-Status: " + getResp.status);
        System.out.println("Roh-JSON   : " + getResp.body.trim());
        anzeigenAusJson(getResp.body);

        // 2) Eigenen Fehler erzeugen
        System.out.println("=== Neuen Fehler setzen (POST postAlarm) ===");
        Response setResp = postAlarm(buildAlarmBody("815", "Testfehler von David"));
        System.out.println("HTTP-Status: " + setResp.status);
        System.out.println("Antwort    : " + setResp.body.trim());

        // Kontrolle
        System.out.println("\n=== Fehler nach dem Setzen ===");
        anzeigenAusJson(getAlarms().body);

        // 3) Fehler wieder loeschen (code "0" + leerer text)
        System.out.println("=== Fehler loeschen (POST postAlarm code=0) ===");
        Response delResp = postAlarm(buildAlarmBody("0", ""));
        System.out.println("HTTP-Status: " + delResp.status);
        System.out.println("Antwort    : " + delResp.body.trim());

        // Endkontrolle
        System.out.println("\n=== Fehler nach dem Loeschen ===");
        anzeigenAusJson(getAlarms().body);
    }


    // ===================================================================
    //  TEIL 1 - HTTP
    // ===================================================================

    /** GET aktuelle Alarme der konfigurierten Anlage. */
    public static Response getAlarms() throws Exception {
        return get(BASE_URL
                + "?page=Logic.Interface"
                + "&name=getAlarms"
                + "&system_id=" + SYSTEM_ID);
    }

    /** POST Alarm setzen / loeschen. */
    public static Response postAlarm(String body) throws Exception {
        String urlString = BASE_URL + "?page=Logic.Interface&name=postAlarm";

        HttpURLConnection con = (HttpURLConnection) new URL(urlString).openConnection();
        con.setRequestMethod("POST");
        con.setRequestProperty("Authorization", AUTH_HEADER);
        con.setRequestProperty("Content-Type", "application/json");
        con.setRequestProperty("Accept", "application/json");

        byte[] daten = body.getBytes(StandardCharsets.UTF_8);
        con.setRequestProperty("Content-Length", String.valueOf(daten.length));
        con.setDoOutput(true);

        try (OutputStream os = con.getOutputStream()) {
            os.write(daten);
            os.flush();
        }
        return readResponse(con);
    }

    /** Generischer GET-Aufruf mit Auth-Header. Praktisch fuer EndpointScanner. */
    public static Response get(String fullUrl) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(fullUrl).openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", AUTH_HEADER);
        conn.setRequestProperty("Accept", "application/json");
        return readResponse(conn);
    }

    /** Baut den JSON-Body fuer postAlarm gemaess Doku. */
    public static String buildAlarmBody(String code, String text) {
        return "{"
                + "\"source\":{\"id\":\"" + SYSTEM_ID + ";" + MODULE_ID + "\"},"
                + "\"type\":\"module\","
                + "\"severity\":\"error\","
                + "\"code\":\"" + code + "\","
                + "\"text\":\"" + text + "\""
                + "}";
    }

    /** Liest Status + Body; bei 4xx/5xx wird der ErrorStream gelesen. */
    static Response readResponse(HttpURLConnection conn) throws Exception {
        int status = conn.getResponseCode();
        InputStream stream = (status >= 200 && status < 400)
                ? conn.getInputStream()
                : conn.getErrorStream();

        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (Scanner sc = new Scanner(stream, StandardCharsets.UTF_8)) {
                while (sc.hasNextLine()) sb.append(sc.nextLine()).append('\n');
            }
        }
        conn.disconnect();
        return new Response(status, sb.toString());
    }


    // ===================================================================
    //  TEIL 2 - JSON Parser (manuell, im Stil von Parser.java)
    // ===================================================================

    /** Holt das system_id aus dem JSON. "?" falls nicht vorhanden. */
    public static String parseSystemId(String json) {
        String w = wertHinter(json, "\"system_id\":\"", "\"", 0);
        return w == null ? "?" : w;
    }

    /** Parst das alarms-Array und liefert eine flache Liste aller Fehler. */
    public static List<Fehler> parseFehler(String json) {
        List<Fehler> liste = new ArrayList<>();
        int idx = 0;
        while (true) {
            int modulStart = json.indexOf("\"module_id\":\"", idx);
            if (modulStart < 0) break;
            modulStart += "\"module_id\":\"".length();
            int modulEnde = json.indexOf("\"", modulStart);
            String moduleId = json.substring(modulStart, modulEnde);

            int errStart = json.indexOf("\"errors\":[", modulEnde);
            if (errStart < 0) { idx = modulEnde; continue; }
            int errEnde = json.indexOf("]", errStart);
            String block = json.substring(errStart, errEnde);

            int eIdx = 0;
            while (true) {
                String code = wertHinter(block, "\"code\":\"", "\"", eIdx);
                if (code == null) break;
                int nachCode = block.indexOf("\"code\":\"", eIdx)
                        + "\"code\":\"".length() + code.length();

                String msg = wertHinter(block, "\"msg\":\"", "\"", nachCode);
                if (msg == null) msg = "";

                liste.add(new Fehler(moduleId, code, msg));

                eIdx = block.indexOf("\"msg\":\"", nachCode);
                if (eIdx < 0) break;
                eIdx += "\"msg\":\"".length() + msg.length();
            }
            idx = errEnde;
        }
        return liste;
    }


    // ===================================================================
    //  TEIL 3 - Anzeige
    // ===================================================================

    /** Komfort: nimmt direkt die JSON-Antwort, parst und druckt sie. */
    public static List<Fehler> anzeigenAusJson(String json) {
        String systemId = parseSystemId(json);
        List<Fehler> liste = parseFehler(json);
        anzeigen(systemId, liste);
        return liste;
    }

    /** Tabelle + ausformulierte Liste auf der Konsole. */
    public static void anzeigen(String systemId, List<Fehler> fehler) {
        final int spalteModul = 36;
        final int spalteCode  = 6;
        final int spalteText  = 36;

        String trenner = "+" + wiederhole("-", spalteModul + 2)
                + "+" + wiederhole("-", spalteCode  + 2)
                + "+" + wiederhole("-", spalteText  + 2) + "+";
        int gesamtbreite = trenner.length() - 4;

        System.out.println();
        System.out.println(trenner);
        System.out.printf ("| %-" + gesamtbreite + "s |%n",
                "Aktuelle Fehlerlage der Anlage: " + systemId);
        System.out.println(trenner);

        if (fehler.isEmpty()) {
            System.out.printf("| %-" + gesamtbreite + "s |%n",
                    "Aktuell sind keine Fehler aktiv.");
            System.out.println(trenner);
            System.out.println();
            return;
        }

        System.out.printf("| %-" + spalteModul + "s | %-" + spalteCode + "s | %-" + spalteText + "s |%n",
                "Modul", "Code", "Meldung");
        System.out.println(trenner);
        for (Fehler f : fehler) {
            String modul   = modulMitKuerzel(f.moduleId);
            String meldung = uebersetzeMeldung(f.msg);
            System.out.printf("| %-" + spalteModul + "s | %-" + spalteCode + "s | %-" + spalteText + "s |%n",
                    kuerzen(modul,    spalteModul),
                    kuerzen(f.code,   spalteCode),
                    kuerzen(meldung,  spalteText));
        }
        System.out.println(trenner);

        // Ausformulierte Zusammenfassung
        System.out.println();
        System.out.println(fehler.size() == 1
                ? "Aktuell ist genau 1 Fehler aktiv:"
                : "Aktuell sind " + fehler.size() + " Fehler aktiv:");
        int nr = 1;
        for (Fehler f : fehler) {
            System.out.println("  " + nr + ". An der "
                    + modulMitKuerzel(f.moduleId)
                    + " meldet die Anlage den Fehler "
                    + f.code + ": \"" + uebersetzeMeldung(f.msg) + "\".");
            nr++;
        }
        System.out.println();
    }


    // ===================================================================
    //  TEIL 4 - Beschriftungen
    //  (Wenn euer Lehrer CR/ZW/RL anders meint: hier den Wert anpassen.)
    // ===================================================================

    private static final Map<String, String> MODUL_NAMEN = new LinkedHashMap<>();
    static {
        MODUL_NAMEN.put("BF", "Befuellstation");
        MODUL_NAMEN.put("PR", "Pruefstation");
        MODUL_NAMEN.put("MO", "Montagestation");
        MODUL_NAMEN.put("AS", "Ausgabestation");
        MODUL_NAMEN.put("PA", "Palettierstation");
        MODUL_NAMEN.put("TR", "Transportband");
        MODUL_NAMEN.put("MS", "Messstation");
        MODUL_NAMEN.put("BS", "Bestueckungsstation");
        MODUL_NAMEN.put("CR", "Carrier (Werkstuecktraeger)");
        MODUL_NAMEN.put("ZW", "Zwischenstation / Zufuehrung");
        MODUL_NAMEN.put("RL", "Rollenbahn / Ruecklauf");
        MODUL_NAMEN.put("HB", "Handhabungsstation");
        MODUL_NAMEN.put("LG", "Lager");
    }

    private static final Map<String, String> MELDUNGEN = new LinkedHashMap<>();
    static {
        MELDUNGEN.put("sensor failure",      "Sensorfehler");
        MELDUNGEN.put("no material",         "Materialmangel");
        MELDUNGEN.put("emergency stop",      "Not-Aus ausgeloest");
        MELDUNGEN.put("motor failure",       "Motorstoerung");
        MELDUNGEN.put("door open",           "Tuer geoeffnet");
        MELDUNGEN.put("overpressure",        "Ueberdruck");
        MELDUNGEN.put("underpressure",       "Unterdruck");
        MELDUNGEN.put("overtemperature",     "Uebertemperatur");
        MELDUNGEN.put("communication error", "Kommunikationsfehler");
    }

    /** "Befuellstation (BF)" - oder das Kuerzel falls unbekannt. */
    public static String modulMitKuerzel(String kuerzel) {
        if (kuerzel == null) return "?";
        String name = MODUL_NAMEN.get(kuerzel);
        return name != null ? (name + " (" + kuerzel + ")") : kuerzel;
    }

    /** Englische API-Meldung -> deutsch. Unbekanntes bleibt unveraendert. */
    public static String uebersetzeMeldung(String original) {
        if (original == null || original.isEmpty()) return "";
        String key = original.trim().toLowerCase();
        String de  = MELDUNGEN.get(key);
        return de != null ? de : original;
    }


    // ===================================================================
    //  Hilfsmethoden + innere Klassen
    // ===================================================================

    /** Liefert den Inhalt zwischen 'praefix' und dem naechsten 'ende' ab Position 'ab'. */
    private static String wertHinter(String text, String praefix, String ende, int ab) {
        int start = text.indexOf(praefix, ab);
        if (start < 0) return null;
        start += praefix.length();
        int stop = text.indexOf(ende, start);
        if (stop < 0) return null;
        return text.substring(start, stop);
    }

    private static String kuerzen(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 1) + "~";
    }

    private static String wiederhole(String s, int n) {
        StringBuilder sb = new StringBuilder(s.length() * n);
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }


    /** HTTP-Antwort: Statuscode + Body. */
    public static class Response {
        public final int status;
        public final String body;
        public Response(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    /** Ein einzelner Fehler-Eintrag (Modul + Code + Meldung). */
    public static class Fehler {
        public final String moduleId;
        public final String code;
        public final String msg;
        public Fehler(String moduleId, String code, String msg) {
            this.moduleId = moduleId;
            this.code = code;
            this.msg = msg;
        }
    }
}
