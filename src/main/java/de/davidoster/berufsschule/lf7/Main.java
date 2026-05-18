package de.davidoster.berufsschule.lf7;

import java.util.List;

public class Main {

    public static void main(String[] args) {

        try {

            RawDataParser parser = new RawDataParser();
            DatabaseInserter db = new DatabaseInserter();

            List<ProcessedSensorData> dataList =
                    parser.parseFile("src/main/resources/AusgabenStationRL.txt");

            db.insertBatch(dataList);

            System.out.println("Import abgeschlossen.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}