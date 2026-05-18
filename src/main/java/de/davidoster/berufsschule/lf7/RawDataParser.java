package de.davidoster.berufsschule.lf7;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RawDataParser {

    public List<ProcessedSensorData> parseFile(String filePath) throws IOException {

        List<ProcessedSensorData> dataList = new ArrayList<>();

        BufferedReader reader = new BufferedReader(new FileReader(filePath));
        String line;

        while ((line = reader.readLine()) != null) {

            String sensor = extractSensor(line);
            String value = extractValue(line);
            String timestamp = extractTimestamp(line);

            if (sensor != null && value != null && timestamp != null) {
                dataList.add(processData(sensor, value, timestamp));
            }
        }

        reader.close();
        return dataList;
    }

    // -----------------------------
    // Extraktion
    // -----------------------------

    private String extractSensor(String line) {
        Pattern pattern = Pattern.compile("Sensor: \"([^\"]+)\"");
        Matcher matcher = pattern.matcher(line);
        return matcher.find() ? matcher.group(1) : null;
    }

    private String extractValue(String line) {
        Pattern pattern = Pattern.compile("value=([^,]+)");
        Matcher matcher = pattern.matcher(line);
        return matcher.find() ? matcher.group(1) : null;
    }

    private String extractTimestamp(String line) {
        Pattern pattern = Pattern.compile("sourceTimestamp=([^,]+)");
        Matcher matcher = pattern.matcher(line);
        return matcher.find() ? matcher.group(1) : null;
    }

    // -----------------------------
    // Aufbereitung
    // -----------------------------

    private ProcessedSensorData processData(String sensor, String value, String timestamp) {

        String cleanedName = cleanSensorName(sensor);
        Object convertedValue = convertValue(value);
        LocalDateTime convertedTimestamp = convertTimestamp(timestamp);

        return new ProcessedSensorData(cleanedName, convertedValue, convertedTimestamp);
    }

    private String cleanSensorName(String raw) {
        return raw;   // nichts verändern!
    }

    private Object convertValue(String rawValue) {

        if (rawValue.equalsIgnoreCase("true") || rawValue.equalsIgnoreCase("false")) {
            return Boolean.parseBoolean(rawValue);
        }

        try {
            return Integer.parseInt(rawValue);
        } catch (NumberFormatException e) {
            return rawValue;
        }
    }

    private LocalDateTime convertTimestamp(String rawTimestamp) {

        rawTimestamp = rawTimestamp.replace(" GMT", "");

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("MM/dd/yy HH:mm:ss.SSSSSSS");

        return LocalDateTime.parse(rawTimestamp, formatter);
    }
}