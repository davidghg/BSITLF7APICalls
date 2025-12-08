package de.davidoster;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Scanner;

public class Parser {

    public static void main(String[] args) {
        String typ = null;

        File ordner = new File("resources");
        File[] dateien = ordner.listFiles((dir, name) -> name.endsWith(".txt"));

        if (dateien == null || dateien.length == 0) {
            System.out.println("Dateien nicht gefunden!");
            return;
        }

        try (FileWriter schreiber = new FileWriter("Ergebnisse.txt")) {
            for (File datei : dateien) {
                System.out.println("\nDatei heißt: " + datei.getName() + "\n");
                schreiber.write("\nDatei heißt: " + datei.getName() + "\n");
                schreiber.write("\n");

                try (Scanner scanner = new Scanner(datei)) {
                    while (scanner.hasNextLine()) {
                        String zeile = scanner.nextLine();

                        typ = zeile.contains("Inputs") ? "Sensor: "
                                : zeile.contains("Outputs") ? "Aktor:  " : typ;

                        if (zeile.contains("+") && zeile.contains("value=")) {

                            String name = zeileBeinhaltet(zeile, "+", "\"");
                            String value = zeileBeinhaltet(zeile, "value=", ",");

                            String data = ermittelDatentyp(value);

                            ergebnisSchreiben(typ, schreiber, name, value, data);
                        }
                    }
                } catch (FileNotFoundException e) {
                    System.err.println("Fehler beim Lesen " + datei.getName());
                    e.printStackTrace();
                }
            }
        } catch (IOException e1) {
            System.err.println("Beim schreiben der Datensätze ist ein Fehler aufgetreten");
            e1.printStackTrace();
        }

    }

    private static void ergebnisSchreiben(String type, FileWriter writer, String name, String value, String data) throws IOException {
        System.out.print(type + name);
        writer.write(type + name);

        for (int i = 0; i < 35 - name.length(); i++) {
            System.out.print(" ");
            writer.write(" ");
        }

        System.out.print(" Value: " + value);
        writer.write(" Value: " + value);

        for (int i = 0; i < 15 - value.length(); i++) {
            System.out.print(" ");
            writer.write(" ");
        }

        System.out.println("Datentyp: " + data);
        writer.write("Datentyp: " + data + "\n");
    }

    private static String ermittelDatentyp(String value) {
        if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
            return "Boolean";
        } else if (value.matches("-?\\d+")) {
            return "Integer";
        } else {
            return null;
        }
    }

    private static String zeileBeinhaltet(String zeile, String name, String ende) {

        int beginn = zeile.indexOf(name);

        if (name.length() > 1) {
            beginn += name.length();
        }

        int end = zeile.indexOf(ende, beginn);

        return zeile.substring(beginn, end);

    }

}
