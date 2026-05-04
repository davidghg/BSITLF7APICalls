package de.davidoster;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Kleiner Client fuer die REST API des Anlagen-MES.
 *
 *  - GET : aktuelle Fehler der Anlage abfragen
 *  - PUT : neuen Fehler setzen / vorhandenen Fehler loeschen
 *          (Fehlercode 0 + leerer Fehlertext = loeschen)
 */
public class MesRestClient {

    // Basis-URL der MES REST API
    private static final String BASE_URL = "http://10.3.0.71:8080/mhubx-cc/module/juwi/action";

    // Authorization-Header (Basic Auth, vorgegeben aus der Aufgabe)
    private static final String AUTH_HEADER = "Basic c3lzdGVtOmNoYW5nZW10";


    public static void main(String[] args) throws Exception {

        // 1) Aktuelle Fehler der kompletten Anlage anzeigen
        System.out.println("=== Aktuelle Fehler (GET) ===");
        String aktuelleFehler = getFehler();
        System.out.println(aktuelleFehler);

        // 2) Eigenen Fehler erzeugen (PUT mit Body)
        System.out.println("\n=== Neuen Fehler setzen (PUT) ===");
        String neuerFehlerBody = "{"
                + "\"errorCode\":42,"
                + "\"errorText\":\"Testfehler von David\""
                + "}";
        int statusSetzen = putFehler(neuerFehlerBody);
        System.out.println("HTTP-Status: " + statusSetzen);

        // Kurz Status der Anlage zeigen
        System.out.println("\n=== Fehler nach dem Setzen (GET) ===");
        System.out.println(getFehler());

        // 3) Fehler wieder loeschen: Code 0 + leerer Text
        System.out.println("\n=== Fehler loeschen (PUT mit Code 0) ===");
        String loeschenBody = "{"
                + "\"errorCode\":0,"
                + "\"errorText\":\"\""
                + "}";
        int statusLoeschen = putFehler(loeschenBody);
        System.out.println("HTTP-Status: " + statusLoeschen);
    }


    /**
     * Holt per GET die aktuelle Fehlerliste der Anlage.
     */
    public static String getFehler() throws Exception {
        URL url = new URL(BASE_URL);

        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", AUTH_HEADER);

        StringBuilder sb = new StringBuilder();
        try (Scanner input = new Scanner(conn.getInputStream(), StandardCharsets.UTF_8)) {
            while (input.hasNextLine()) {
                sb.append(input.nextLine()).append('\n');
            }
        } finally {
            conn.disconnect();
        }
        return sb.toString();
    }


    /**
     * Sendet per PUT einen Fehler-Body an die Anlage.
     * Mit errorCode = 0 und leerem errorText wird der aktuelle Fehler geloescht.
     *
     * @param body JSON-String, z.B. {"errorCode":42,"errorText":"..." }
     * @return HTTP-Statuscode
     */
    public static int putFehler(String body) throws Exception {
        URL url = new URL(BASE_URL);

        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setRequestMethod("PUT");
        con.setRequestProperty("Authorization", AUTH_HEADER);
        con.setRequestProperty("Content-Type", "application/json");

        byte[] daten = body.getBytes(StandardCharsets.UTF_8);
        con.setRequestProperty("Content-Length", String.valueOf(daten.length));
        con.setDoOutput(true);

        try (OutputStream os = con.getOutputStream()) {
            os.write(daten);
            os.flush();
        }

        int status = con.getResponseCode();
        con.disconnect();
        return status;
    }
}
