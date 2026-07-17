package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

public class ReattemptGrantDAO {
    public void ensureSchema() throws SQLException {
        try (Connection conn = DBUtil.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS exam_reattempt_grants (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      exam_id INT NOT NULL,
                      student_id INT NOT NULL,
                      granted_by INT NULL,
                      new_start_time DATETIME NOT NULL,
                      new_end_time DATETIME NOT NULL,
                      reason VARCHAR(500),
                      status ENUM('ACTIVE','USED','REVOKED') NOT NULL DEFAULT 'ACTIVE',
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                      FOREIGN KEY (exam_id) REFERENCES exams(id) ON DELETE CASCADE,
                      FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE,
                      FOREIGN KEY (granted_by) REFERENCES users(id) ON DELETE SET NULL,
                      INDEX idx_reattempt_exam_student_status (exam_id, student_id, status)
                    ) ENGINE=InnoDB
                    """);
            addColumnIfMissing(conn, "exam_attempts", "reattempt_grant_id",
                    "ALTER TABLE exam_attempts ADD COLUMN reattempt_grant_id BIGINT NULL");
            addIndexIfMissing(conn, "exam_attempts", "reattempt_marker",
                    "ALTER TABLE exam_attempts ADD INDEX reattempt_marker (reattempt_grant_id)");
            try {
                stmt.executeUpdate("ALTER TABLE exam_attempts MODIFY status ENUM('IN_PROGRESS','SUBMITTED','AUTO_SUBMITTED','ABANDONED') NOT NULL DEFAULT 'IN_PROGRESS'");
            } catch (SQLException ignored) {
                // Older MySQL variants can reject no-op enum changes; existing valid schemas continue to work.
            }
        }
    }

    public JSONArray listMissedStudents(int actorId, String role, int examId) throws SQLException {
        ensureSchema();
        if (!canManageExam(actorId, role, examId)) {
            return null;
        }
        String sql = """
                SELECT u.id, u.name, u.email,
                       COALESCE(MAX(CASE
                         WHEN ea.status IN ('IN_PROGRESS','ABANDONED') THEN ea.status
                         WHEN ea.id IS NULL THEN 'NEVER_STARTED'
                         ELSE NULL
                       END), 'NEVER_STARTED') AS attempt_status
                FROM users u
                JOIN exams e ON e.id = ?
                LEFT JOIN exam_attempts ea ON ea.student_id = u.id AND ea.exam_id = e.id
                WHERE u.role = 'STUDENT'
                  AND COALESCE(u.is_active, 1) = 1
                  AND e.end_time IS NOT NULL
                  AND e.end_time < CURRENT_TIMESTAMP
                  AND NOT EXISTS (
                    SELECT 1 FROM exam_attempts done
                    WHERE done.exam_id = e.id
                      AND done.student_id = u.id
                      AND done.status IN ('SUBMITTED','AUTO_SUBMITTED')
                  )
                GROUP BY u.id, u.name, u.email
                ORDER BY u.name
                """;
        JSONArray students = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String status = rs.getString("attempt_status");
                    students.put(new JSONObject()
                            .put("studentId", rs.getInt("id"))
                            .put("name", rs.getString("name"))
                            .put("email", rs.getString("email"))
                            .put("attemptStatus", "IN_PROGRESS".equals(status) || "ABANDONED".equals(status)
                                    ? "INCOMPLETE"
                                    : "NEVER_STARTED"));
                }
            }
        }
        return students;
    }

    public JSONObject createGrant(int actorId, String role, int examId, JSONObject input) throws SQLException {
        ensureSchema();
        if (!canManageExam(actorId, role, examId)) {
            return null;
        }
        int studentId = input.optInt("studentId", input.optInt("student_id", -1));
        LocalDateTime start = parseTime(input.optString("newStartTime", input.optString("new_start_time", "")));
        LocalDateTime end = parseTime(input.optString("newEndTime", input.optString("new_end_time", "")));
        String reason = input.optString("reason", "").trim();
        if (studentId < 1) {
            throw new IllegalArgumentException("Student is required.");
        }
        if (start == null || end == null) {
            throw new IllegalArgumentException("New start time and end time are required.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("New end time must be after new start time.");
        }
        if (reason.length() > 500) {
            throw new IllegalArgumentException("Reason must be 500 characters or less.");
        }
        if (!isMissedStudent(examId, studentId)) {
            throw new IllegalArgumentException("This student has not missed this exam.");
        }
        if (activeGrantId(examId, studentId) != null) {
            throw new IllegalArgumentException("This student already has an active re-attempt grant for this exam.");
        }

        String sql = """
                INSERT INTO exam_reattempt_grants
                (exam_id, student_id, granted_by, new_start_time, new_end_time, reason, status)
                VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')
                """;
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, studentId);
            stmt.setInt(3, actorId);
            stmt.setTimestamp(4, Timestamp.valueOf(start));
            stmt.setTimestamp(5, Timestamp.valueOf(end));
            stmt.setString(6, reason.isBlank() ? null : reason);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return getGrant(keys.getLong(1));
                }
            }
        }
        throw new SQLException("Creating re-attempt grant failed, no ID obtained.");
    }

    public JSONArray listGrants(int actorId, String role, int examId) throws SQLException {
        ensureSchema();
        if (!canManageExam(actorId, role, examId)) {
            return null;
        }
        String sql = """
                SELECT g.id, g.student_id, u.name, u.email, g.new_start_time, g.new_end_time, g.status, g.reason
                FROM exam_reattempt_grants g
                JOIN users u ON u.id = g.student_id
                WHERE g.exam_id = ?
                ORDER BY g.created_at DESC
                """;
        JSONArray grants = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    grants.put(grantJson(rs));
                }
            }
        }
        return grants;
    }

    public boolean revokeGrant(int actorId, String role, long grantId) throws SQLException {
        ensureSchema();
        JSONObject grant = getGrant(grantId);
        if (grant == null || !"ACTIVE".equals(grant.optString("status"))) {
            return false;
        }
        if (!canManageExam(actorId, role, grant.getInt("examId"))) {
            return false;
        }
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE exam_reattempt_grants SET status = 'REVOKED' WHERE id = ? AND status = 'ACTIVE'")) {
            stmt.setLong(1, grantId);
            return stmt.executeUpdate() > 0;
        }
    }

    public Integer activeGrantId(int examId, int studentId) throws SQLException {
        ensureSchema();
        String sql = """
                SELECT id FROM exam_reattempt_grants
                WHERE exam_id = ? AND student_id = ? AND status = 'ACTIVE'
                ORDER BY created_at DESC
                LIMIT 1
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt("id") : null;
            }
        }
    }

    private JSONObject getGrant(long grantId) throws SQLException {
        String sql = """
                SELECT g.id, g.exam_id, g.student_id, u.name, u.email, g.new_start_time, g.new_end_time, g.status, g.reason
                FROM exam_reattempt_grants g
                JOIN users u ON u.id = g.student_id
                WHERE g.id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, grantId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? grantJson(rs) : null;
            }
        }
    }

    private boolean canManageExam(int actorId, String role, int examId) throws SQLException {
        if ("ADMIN".equalsIgnoreCase(role)) {
            return examExists(examId);
        }
        String sql = "SELECT 1 FROM exams WHERE id = ? AND teacher_id = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, actorId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean examExists(int examId) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM exams WHERE id = ?")) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean isMissedStudent(int examId, int studentId) throws SQLException {
        String sql = """
                SELECT 1
                FROM exams e
                JOIN users u ON u.id = ? AND u.role = 'STUDENT' AND COALESCE(u.is_active, 1) = 1
                WHERE e.id = ?
                  AND e.end_time IS NOT NULL
                  AND e.end_time < CURRENT_TIMESTAMP
                  AND NOT EXISTS (
                    SELECT 1 FROM exam_attempts done
                    WHERE done.exam_id = e.id
                      AND done.student_id = u.id
                      AND done.status IN ('SUBMITTED','AUTO_SUBMITTED')
                  )
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private JSONObject grantJson(ResultSet rs) throws SQLException {
        JSONObject grant = new JSONObject()
                .put("grantId", rs.getLong("id"))
                .put("studentId", rs.getInt("student_id"))
                .put("studentName", rs.getString("name"))
                .put("studentEmail", rs.getString("email"))
                .put("newStartTime", timestampString(rs, "new_start_time"))
                .put("newEndTime", timestampString(rs, "new_end_time"))
                .put("status", rs.getString("status"))
                .put("reason", rs.getString("reason") == null ? JSONObject.NULL : rs.getString("reason"));
        if (rsHasColumn(rs, "exam_id")) {
            grant.put("examId", rs.getInt("exam_id"));
        }
        return grant;
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.replace(" ", "T");
        try {
            return LocalDateTime.parse(normalized.length() == 16 ? normalized + ":00" : normalized);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Use a valid date and time.");
        }
    }

    private void addColumnIfMissing(Connection conn, String table, String column, String sql) throws SQLException {
        DatabaseMetaData metaData = conn.getMetaData();
        try (ResultSet rs = metaData.getColumns(conn.getCatalog(), null, table, column)) {
            if (!rs.next()) {
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.executeUpdate();
                }
            }
        }
    }

    private void addIndexIfMissing(Connection conn, String table, String index, String sql) throws SQLException {
        DatabaseMetaData metaData = conn.getMetaData();
        try (ResultSet rs = metaData.getIndexInfo(conn.getCatalog(), null, table, false, false)) {
            while (rs.next()) {
                if (index.equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                    return;
                }
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        }
    }

    private String timestampString(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? JSONObject.NULL.toString() : timestamp.toLocalDateTime().toString();
    }

    private boolean rsHasColumn(ResultSet rs, String column) {
        try {
            rs.findColumn(column);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }
}
