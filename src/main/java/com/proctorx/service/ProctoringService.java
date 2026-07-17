package com.proctorx.service;

import com.proctorx.dao.SettingsDAO;
import com.proctorx.dao.StudentDAO;
import com.proctorx.util.DBUtil;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ProctoringService {
    private final SettingsDAO settingsDAO = new SettingsDAO();
    private final StudentDAO studentDAO = new StudentDAO();

    public JSONObject recordEvent(int studentId, int attemptId, String eventType, int warningCount, String detail) throws SQLException {
        if (!studentDAO.ownsAttempt(studentId, attemptId)) {
            return null;
        }

        ensureLogColumns();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO proctoring_logs (attempt_id, student_id, event_type, warning_count, detail)
                     VALUES (?, ?, ?, ?, ?)
                     """)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            stmt.setString(3, eventType);
            stmt.setInt(4, warningCount);
            stmt.setString(5, detail == null || detail.isBlank() ? null : detail);
            stmt.executeUpdate();
        }

        int maxWarnings = settingsDAO.getInt("max_warnings", 3);
        boolean autoSubmit = settingsDAO.getBoolean("auto_submit_enabled", true);
        boolean shouldSubmit = warningCount >= maxWarnings && autoSubmit;

        if (shouldSubmit) {
            recordAutoSubmitEvent(studentId, attemptId, warningCount, maxWarnings);
            studentDAO.autoSubmitAttempt(studentId, attemptId);
        }

        return new JSONObject()
                .put("action", shouldSubmit ? "submit" : "warn")
                .put("currentWarnings", warningCount)
                .put("maxWarnings", maxWarnings);
    }

    private void recordAutoSubmitEvent(int studentId, int attemptId, int warningCount, int maxWarnings) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO proctoring_logs (attempt_id, student_id, event_type, warning_count, detail)
                     VALUES (?, ?, 'AUTO_SUBMIT', ?, ?)
                     """)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            stmt.setInt(3, warningCount);
            stmt.setString(4, "warning limit reached: " + warningCount + "/" + maxWarnings);
            stmt.executeUpdate();
        }
    }

    private void ensureLogColumns() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            addColumnIfMissing(conn, "detail", "ALTER TABLE proctoring_logs ADD COLUMN detail VARCHAR(255) NULL");
            addColumnIfMissing(conn, "student_id", "ALTER TABLE proctoring_logs ADD COLUMN student_id INT NULL");
        }
    }

    private void addColumnIfMissing(Connection conn, String column, String ddl) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getColumns(null, null, "proctoring_logs", column)) {
            if (rs.next()) {
                return;
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
            stmt.executeUpdate();
        }
    }
}
