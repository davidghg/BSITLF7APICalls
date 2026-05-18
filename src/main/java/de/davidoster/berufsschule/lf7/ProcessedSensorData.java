package de.davidoster.berufsschule.lf7;

import java.time.LocalDateTime;

public class ProcessedSensorData {

    private String sensorName;
    private Object value;
    private LocalDateTime timestamp;

    public ProcessedSensorData(String sensorName, Object value, LocalDateTime timestamp) {
        this.sensorName = sensorName;
        this.value = value;
        this.timestamp = timestamp;
    }

    public String getSensorName() {
        return sensorName;
    }

    public Object getValue() {
        return value;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}