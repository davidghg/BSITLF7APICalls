package de.davidoster.berufsschule.lf7;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

public class DatabaseInserter {

    private static final String URL =
            "jdbc:mysql://localhost:3306/industrie40?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PASSWORD = "";

    public void insertBatch(List<ProcessedSensorData> dataList) throws Exception {

        Connection conn = DriverManager.getConnection(URL, USER, PASSWORD);

        // AutoCommit deaktivieren für Batch
        conn.setAutoCommit(false);

        String insertSQL = "INSERT INTO datacrawl (station_id, sensor_id, order_id, timestamp) VALUES (?, ?, ?, ?)";
        PreparedStatement insertStmt = conn.prepareStatement(insertSQL);

        for (ProcessedSensorData data : dataList) {

            int sensorId = getSensorId(conn, data.getSensorName());
            int stationId = getStationId(conn, sensorId);

            insertStmt.setInt(1, stationId);
            insertStmt.setInt(2, sensorId);
            insertStmt.setNull(3, java.sql.Types.INTEGER); // order_id
            insertStmt.setObject(4, data.getTimestamp());

            insertStmt.addBatch();
        }

        insertStmt.executeBatch();
        conn.commit();

        insertStmt.close();
        conn.close();

        System.out.println("Batch-Insert erfolgreich abgeschlossen.");
    }

    // -----------------------------------
    // Sensorname → sensor_id
    // -----------------------------------
    private int getSensorId(Connection conn, String sensorName) throws Exception {

        String sql = "SELECT sensor_id FROM sensor WHERE bezeichnung = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setString(1, sensorName);

        ResultSet rs = pstmt.executeQuery();

        if (rs.next()) {
            int id = rs.getInt("sensor_id");
            rs.close();
            pstmt.close();
            return id;
        }

        rs.close();
        pstmt.close();

        throw new RuntimeException("Sensor nicht gefunden: " + sensorName);
    }

    // -----------------------------------
    // sensor_id → station_id
    // -----------------------------------
    private int getStationId(Connection conn, int sensorId) throws Exception {

        String sql = "SELECT station_id FROM sensor WHERE sensor_id = ?";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, sensorId);

        ResultSet rs = pstmt.executeQuery();

        if (rs.next()) {
            int id = rs.getInt("station_id");
            rs.close();
            pstmt.close();
            return id;
        }

        rs.close();
        pstmt.close();

        throw new RuntimeException("Station nicht gefunden für Sensor: " + sensorId);
    }
}