package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;

public class ProctoringLogDAO {
    public void ensureLogColumns() {
        try (Connection conn = DBUtil.getConnection(); Statement stmt = conn.createStatement()) {
            try {
                stmt.executeUpdate("ALTER TABLE proctoring_logs ADD COLUMN detail VARCHAR(255) NULL");
            } catch (SQLException ignored) {
                // Column already exists.
            }
            try {
                stmt.executeUpdate("ALTER TABLE proctoring_logs ADD COLUMN student_id INT NULL");
            } catch (SQLException ignored) {
                // Column already exists.
            }
        } catch (SQLException ignored) {
            // Logging should never block exam/result flows.
        }
    }

    public JSONObject getAttemptLogsForTeacher(int teacherId, int attemptId) throws SQLException {
        ensureLogColumns();
        try (Connection conn = DBUtil.getConnection()) {
            JSONObject attempt = getAttemptInfo(conn, teacherId, attemptId);
            if (attempt == null) {
                return null;
            }
            JSONArray logs = getLogs(conn, attemptId, attempt.optString("startTime", null));
            return new JSONObject().put("attempt", attempt).put("logs", logs);
        }
    }

    private JSONObject getAttemptInfo(Connection conn, int teacherId, int attemptId) throws SQLException {
        String sql = """
                SELECT ea.id, ea.start_time, ea.end_time, ea.status,
                       u.name AS student_name, u.email AS student_email,
                       e.id AS exam_id, e.title AS exam_title,
                       COALESCE(MAX(pl.warning_count), 0) AS final_warning_count
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                JOIN exams e ON e.id = ea.exam_id
                LEFT JOIN proctoring_logs pl ON pl.attempt_id = ea.id
                WHERE ea.id = ? AND e.teacher_id = ?
                GROUP BY ea.id, ea.start_time, ea.end_time, ea.status, u.name, u.email, e.id, e.title
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new JSONObject()
                        .put("attemptId", rs.getInt("id"))
                        .put("examId", rs.getInt("exam_id"))
                        .put("examTitle", rs.getString("exam_title"))
                        .put("studentName", rs.getString("student_name"))
                        .put("studentEmail", rs.getString("student_email"))
                        .put("status", rs.getString("status"))
                        .put("startTime", timestampString(rs, "start_time"))
                        .put("endTime", timestampString(rs, "end_time"))
                        .put("finalWarningCount", rs.getInt("final_warning_count"));
            }
        }
    }

    private JSONArray getLogs(Connection conn, int attemptId, String startTimeValue) throws SQLException {
        String sql = """
                SELECT id, event_type, event_time, warning_count, detail
                FROM proctoring_logs
                WHERE attempt_id = ?
                ORDER BY event_time ASC
                """;
        LocalDateTime start = parseTime(startTimeValue);
        JSONArray logs = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp eventTime = rs.getTimestamp("event_time");
                    logs.put(new JSONObject()
                            .put("id", rs.getInt("id"))
                            .put("eventType", rs.getString("event_type"))
                            .put("eventTime", eventTime == null ? JSONObject.NULL : eventTime.toLocalDateTime().toString())
                            .put("timeIntoExam", formatOffset(start, eventTime))
                            .put("warningCount", rs.getInt("warning_count"))
                            .put("detail", rs.getString("detail")));
                }
            }
        }
        return logs;
    }

    private String formatOffset(LocalDateTime start, Timestamp eventTime) {
        if (start == null || eventTime == null) {
            return "00:00:00";
        }
        long seconds = Math.max(0, Duration.between(start, eventTime.toLocalDateTime()).getSeconds());
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long remaining = seconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, remaining);
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.equals("null") || value.isBlank()) {
            return null;
        }
        return LocalDateTime.parse(value);
    }

    private String timestampString(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? JSONObject.NULL.toString() : timestamp.toLocalDateTime().toString();
    }
}
