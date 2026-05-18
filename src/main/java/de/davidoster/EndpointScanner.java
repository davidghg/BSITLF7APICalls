package de.davidoster;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Probiert alle dokumentierten GET-Endpoints der mHubX REST-API automatisch durch
 * (laut "Rest API_tester.pdf") und zeigt:
 *   - HTTP-Status
 *   - die ersten Zeichen des JSON-Bodys
 *
 * Zusaetzlich extrahiert er aus den Antworten dynamisch alle echten
 *   - system_id's   (Stationen)
 *   - module_id's   (Module innerhalb einer Station)
 *
 * So musst du keine Modul- oder Stationsnamen mehr raten.
 *
 * Die POST-Endpoints werden nur als Liste ausgegeben - die kann man nicht
 * sinnvoll "scannen", ohne in die Anlage einzugreifen.
 */
public class EndpointScanner {

    /** Eine GET-Anfrage: Anzeige-Name, URL-Suffix (alles nach BASE_URL), Beschreibung. */
    private static class GetEndpoint {
        final String name;
        final String urlSuffix;
        final String beschreibung;

        GetEndpoint(String name, String urlSuffix, String beschreibung) {
            this.name = name;
            this.urlSuffix = urlSuffix;
            this.beschreibung = beschreibung;
        }
    }

    /** Statisch dokumentierte POST-Endpoints (nur zur Anzeige, nicht ausgefuehrt). */
    private static final String[][] POST_ENDPOINTS = {
            {"doImport (ProdOrder)",   "?page=Logic.ProdOrder&name=doImport",  "Produktionsauftraege importieren"},
            {"doImport (Controller)",  "?page=Logic.Controller&name=doImport", "Geraet (Controller) anlegen"},
            {"postEvent",              "?page=Logic.Interface&name=postEvent", "Modul-Event senden (PROD_COUNT, AUTO_START, AUTO_STOP)"},
            {"postAlarm",              "?page=Logic.Interface&name=postAlarm", "Alarm setzen / loeschen (code=0 = loeschen)"},
            {"postMeasurement",        "?page=Logic.Interface&name=postMeasurement", "Messwert (z.B. Temperatur) senden"},
            {"postLogMsg",             "?page=Logic.Interface&name=postLogMsg&id=cps1;BF", "Log-Nachricht zu einem Modul"},
    };


    public static void main(String[] args) throws Exception {

        System.out.println("==========================================================");
        System.out.println("  Endpoint-Scanner fuer " + MesClient.BASE_URL);
        System.out.println("  Anlage: " + MesClient.SYSTEM_ID);
        System.out.println("==========================================================");

        // Alle dokumentierten GET-Endpoints zusammenstellen
        GetEndpoint[] endpoints = baueGetEndpoints(MesClient.SYSTEM_ID);

        // Sammelbecken fuer entdeckte Module
        Set<String> entdeckteModule = new LinkedHashSet<>();
        Set<String> entdeckteSysteme = new LinkedHashSet<>();

        // Jeden Endpoint anpingen
        for (GetEndpoint e : endpoints) {
            scanne(e, entdeckteModule, entdeckteSysteme);
        }

        // Aktive Module-Probe: typische Modulnamen durchprobieren.
        // Setzt kurz einen Test-Alarm pro Kandidat und prueft, ob er in
        // getAlarms auftaucht. Direkt danach wird wieder geloescht.
        System.out.println();
        System.out.println("--> Module-Probe (setzt/loescht Test-Alarme)");
        String[] kandidaten = { "BF", "PR", "MO", "AS", "PA", "TR", "MS", "BS" };
        for (String m : kandidaten) {
            try {
                probeModuleId(MesClient.SYSTEM_ID, m, entdeckteModule);
            } catch (Exception ex) {
                System.out.println("    Probe '" + m + "' fehlgeschlagen: " + ex.getMessage());
            }
        }
        System.out.println("    fertig.");

        // Zusammenfassung
        System.out.println();
        System.out.println("==========================================================");
        System.out.println("  Zusammenfassung");
        System.out.println("==========================================================");

        System.out.println("Gefundene Stationen (system_id):");
        if (entdeckteSysteme.isEmpty()) {
            System.out.println("  (keine)");
        } else {
            for (String s : entdeckteSysteme) System.out.println("  - " + s);
        }

        System.out.println("\nGefundene Module (module_id):");
        if (entdeckteModule.isEmpty()) {
            System.out.println("  (keine - aktuell ist evtl. kein Alarm/Operation aktiv,");
            System.out.println("           dann liefert die API keine Module mit)");
        } else {
            for (String m : entdeckteModule) System.out.println("  - " + m);
        }

        System.out.println("\nDokumentierte POST-Endpoints (manuell aufrufbar):");
        for (String[] p : POST_ENDPOINTS) {
            System.out.printf("  %-25s %s%n", p[0], p[2]);
            System.out.printf("    URL: %s%s%n", MesClient.BASE_URL, p[1]);
        }
        System.out.println();
    }


    /**
     * Erzeugt die Liste aller GET-Endpoints aus der PDF-Doku, mit der
     * angegebenen system_id als Default.
     */
    private static GetEndpoint[] baueGetEndpoints(String systemId) {
        String sys = "&system_id=" + systemId;
        String src = "&source=system";
        String mBase = "?page=Logic.Interface&name=getMeasurement" + src;

        return new GetEndpoint[] {
                new GetEndpoint("getAlarms",
                        "?page=Logic.Interface&name=getAlarms" + sys,
                        "Aktuelle Fehler/Alarme der Anlage"),

                new GetEndpoint("getMeasurement: alle Systeme + alle Messwerte",
                        mBase + "&system_id=*&msm_id=*",
                        "Discovery aller Stationen"),

                new GetEndpoint("getMeasurement: avail_state",
                        mBase + sys + "&msm_id=avail_state",
                        "Verfuegbarkeitsstatus + Ampelfarbe"),

                new GetEndpoint("getMeasurement: performance",
                        mBase + sys + "&msm_id=performance",
                        "Geschwindigkeit (qty/min)"),

                new GetEndpoint("getMeasurement: yield",
                        mBase + sys + "&msm_id=yield",
                        "Ausbeute (Gutteile in %)"),

                new GetEndpoint("getMeasurement: scrap",
                        mBase + sys + "&msm_id=scrap",
                        "Ausschuss"),

                new GetEndpoint("getMeasurement: good_prod",
                        mBase + sys + "&msm_id=good_prod",
                        "Gutproduktion"),

                new GetEndpoint("getMeasurement: oee",
                        mBase + sys + "&msm_id=oee",
                        "Overall Equipment Effectiveness"),

                new GetEndpoint("getMeasurement: current_op",
                        mBase + sys + "&msm_id=current_op",
                        "Aktuelle Operation + Statistiken"),
        };
    }


    /**
     * Ruft einen Endpoint auf, druckt das Ergebnis kompakt und sammelt nebenbei
     * gefundene system_id's und module_id's ein.
     */
    private static void scanne(GetEndpoint e,
                               Set<String> module,
                               Set<String> systeme) throws Exception {

        String url = MesClient.BASE_URL + e.urlSuffix;

        System.out.println();
        System.out.println("--> " + e.name);
        System.out.println("    " + e.beschreibung);
        System.out.println("    URL: " + url);

        try {
            MesClient.Response r = MesClient.get(url);
            System.out.println("    HTTP-Status: " + r.status);
            System.out.println("    Body: " + kuerzen(r.body, 200));

            // Module + Systeme aus dem Body extrahieren
            sammleAlle(r.body, "\"module_id\":\"", module);
            sammleAlle(r.body, "\"system_id\":\"", systeme);
            // im /systems/<id>/-Format kommt system_id auch als JSON-Key vor:
            sammleSystemsKeys(r.body, systeme);
        } catch (Exception ex) {
            System.out.println("    FEHLER: " + ex.getClass().getSimpleName()
                    + " - " + ex.getMessage());
        }
    }


    /** Sucht alle Vorkommen von praefix...\" und legt die Werte in der Menge ab. */
    private static void sammleAlle(String text, String praefix, Set<String> ziel) {
        int idx = 0;
        while (true) {
            int s = text.indexOf(praefix, idx);
            if (s < 0) break;
            s += praefix.length();
            int e = text.indexOf("\"", s);
            if (e < 0) break;
            String wert = text.substring(s, e);
            if (!wert.isEmpty()) ziel.add(wert);
            idx = e;
        }
    }


    /**
     * Im JSON von getMeasurement?system_id=* sehen die Stationen so aus:
     *   "systems":{"cps1":{...},"s0":{"errors":["Unknown system s0"]}}
     *
     * Wir extrahieren die Schluessel auf Top-Level und filtern alle, deren
     * Wert ein "Unknown system"-Fehler ist (False Positives wie s0 oder "").
     */
    private static void sammleSystemsKeys(String text, Set<String> ziel) {
        int sysIdx = text.indexOf("\"systems\":{");
        if (sysIdx < 0) return;
        int pos = sysIdx + "\"systems\":{".length();
        int tiefe = 1;
        String letzterKey = null;

        while (pos < text.length() && tiefe > 0) {
            char c = text.charAt(pos);
            if (c == '"' && tiefe == 1) {
                int e = text.indexOf("\"", pos + 1);
                if (e < 0) break;
                letzterKey = text.substring(pos + 1, e);
                pos = e + 1;
                continue;
            }
            if (c == '{') {
                tiefe++;
                // Den Wert-Block des aktuellen Keys einsehen, um False Positives auszufiltern
                if (tiefe == 2 && letzterKey != null && !letzterKey.isEmpty()) {
                    int blockEnde = findeBlockEnde(text, pos);
                    String block = (blockEnde > pos) ? text.substring(pos, blockEnde) : "";
                    if (!block.contains("Unknown system")) {
                        ziel.add(letzterKey);
                    }
                    letzterKey = null;
                }
            } else if (c == '}') {
                tiefe--;
            }
            pos++;
        }
    }


    /** Findet die Position der schliessenden '}'-Klammer zu der Klammer an Position 'start'. */
    private static int findeBlockEnde(String text, int start) {
        int tiefe = 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') tiefe++;
            else if (c == '}') {
                tiefe--;
                if (tiefe == 0) return i + 1;
            }
        }
        return text.length();
    }


    /**
     * Setzt einmalig einen Test-Alarm auf der angegebenen Anlage,
     * liest danach getAlarms und extrahiert die module_id aus der Antwort.
     * Loescht den Alarm anschliessend wieder.
     *
     * Damit kann man die echten Modul-IDs der Anlage entdecken,
     * auch wenn gerade kein Alarm aktiv ist.
     *
     * Achtung: greift kurz in die Anlage ein - bitte nicht auf einer
     * laufenden Produktion ausfuehren.
     */
    public static void probeModuleId(String systemId, String moduleKandidat,
                                     Set<String> entdeckt) throws Exception {
        // 1) Alarm setzen
        String setBody = "{"
                + "\"source\":{\"id\":\"" + systemId + ";" + moduleKandidat + "\"},"
                + "\"type\":\"module\","
                + "\"severity\":\"error\","
                + "\"code\":\"999\","
                + "\"text\":\"Probe von EndpointScanner\""
                + "}";
        MesClient.postAlarm(setBody);

        // 2) getAlarms abrufen und module_id einsammeln
        MesClient.Response r = MesClient.getAlarms();
        sammleAlle(r.body, "\"module_id\":\"", entdeckt);

        // 3) Alarm wieder loeschen
        String clear = "{"
                + "\"source\":{\"id\":\"" + systemId + ";" + moduleKandidat + "\"},"
                + "\"type\":\"module\","
                + "\"severity\":\"error\","
                + "\"code\":\"0\","
                + "\"text\":\"\""
                + "}";
        MesClient.postAlarm(clear);
    }


    private static String kuerzen(String s, int max) {
        if (s == null) return "";
        String einzeilig = s.replace("\n", " ").replace("\r", " ").trim();
        return einzeilig.length() <= max ? einzeilig : einzeilig.substring(0, max) + " ...";
    }
}
