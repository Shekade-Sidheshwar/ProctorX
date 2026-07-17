package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

public class EmailLogDAO {
    public void log(int studentId, String emailType, String status) {
        log(studentId, emailType, status, null);
    }

    public void log(int studentId, String emailType, String status, Integer attemptId) {
        if (upsert(studentId, emailType, status, attemptId, "student_id")) {
            return;
        }
        upsert(studentId, emailType, status, attemptId, "user_id");
    }

    private boolean upsert(int studentId, String emailType, String status, Integer attemptId, String studentColumn) {
        try (Connection conn = DBUtil.getConnection()) {
            ensureEmailLogIndex(conn);
            try (PreparedStatement stmt = conn.prepareStatement("""
                    INSERT INTO email_logs (%s, email_type, status, attempt_id)
                    VALUES (?, ?, ?, ?)
                    ON DUPLICATE KEY UPDATE status = VALUES(status), sent_at = CURRENT_TIMESTAMP
                    """.formatted(studentColumn))) {
            stmt.setInt(1, studentId);
            stmt.setString(2, emailType);
            stmt.setString(3, status);
                if (attemptId == null) {
                    stmt.setNull(4, java.sql.Types.INTEGER);
                } else {
                    stmt.setInt(4, attemptId);
                }
            stmt.executeUpdate();
            }
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    public JSONArray listRecent(int limit) throws SQLException {
        return listRecentRows(limit);
    }

    public boolean deleteById(int id) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM email_logs WHERE id = ?")) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public int deleteAll() throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM email_logs")) {
            return stmt.executeUpdate();
        }
    }

    private JSONArray listRecentRows(int limit) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            ensureEmailLogIndex(conn);
        }
        String sql = """
                SELECT el.id, el.student_id, u.name, u.email, el.email_type, el.sent_at, el.status
                FROM email_logs el
                JOIN users u ON u.id = el.student_id
                JOIN (
                    SELECT student_id, email_type, COALESCE(attempt_id, -1) AS attempt_key, MIN(id) AS id
                    FROM email_logs
                    GROUP BY student_id, email_type, COALESCE(attempt_id, -1)
                ) unique_el ON unique_el.id = el.id
                ORDER BY el.sent_at DESC
                LIMIT ?
                """;
        JSONArray logs = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, Math.max(1, Math.min(limit, 200)));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject log = new JSONObject();
                    log.put("id", rs.getInt("id"));
                    log.put("studentId", rs.getInt("student_id"));
                    log.put("studentName", rs.getString("name"));
                    log.put("studentEmail", rs.getString("email"));
                    log.put("emailType", rs.getString("email_type"));
                    log.put("sentAt", timestampString(rs, "sent_at"));
                    log.put("status", rs.getString("status"));
                    logs.put(log);
                }
            }
        }
        return logs;
    }

    private String timestampString(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? JSONObject.NULL.toString() : timestamp.toLocalDateTime().toString();
    }

    private void ensureEmailLogIndex(Connection conn) throws SQLException {
        createTableIfMissing(conn);
        ensureStudentIdColumn(conn);
        addColumnIfMissing(conn, "attempt_id", "ALTER TABLE email_logs ADD COLUMN attempt_id INT NULL");
        dropIndexIfExists(conn, "ux_email_logs_student_type");
        deleteDuplicateEmailRows(conn);
        try (ResultSet rs = conn.getMetaData().getIndexInfo(conn.getCatalog(), null, "email_logs", false, false)) {
            while (rs.next()) {
                if ("ux_email_logs_student_type_attempt".equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                    return;
                }
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "ALTER TABLE email_logs ADD UNIQUE INDEX ux_email_logs_student_type_attempt (student_id, email_type, attempt_id)")) {
            stmt.executeUpdate();
        }
    }

    private void ensureStudentIdColumn(Connection conn) throws SQLException {
        boolean hasStudentId = hasColumn(conn, "student_id");
        boolean hasUserId = hasColumn(conn, "user_id");
        if (!hasStudentId) {
            try (PreparedStatement stmt = conn.prepareStatement("ALTER TABLE email_logs ADD COLUMN student_id INT NULL")) {
                stmt.executeUpdate();
            }
        }
        if (hasUserId) {
            try (PreparedStatement stmt = conn.prepareStatement("""
                    UPDATE email_logs
                    SET student_id = user_id
                    WHERE student_id IS NULL
                    """)) {
                stmt.executeUpdate();
            }
        }
    }

    private void createTableIfMissing(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                CREATE TABLE IF NOT EXISTS email_logs (
                  id INT AUTO_INCREMENT PRIMARY KEY,
                  student_id INT NOT NULL,
                  email_type VARCHAR(100) NOT NULL,
                  sent_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                  status VARCHAR(50) NOT NULL,
                  attempt_id INT NULL
                ) ENGINE=InnoDB
                """)) {
            stmt.executeUpdate();
        }
    }

    private void deleteDuplicateEmailRows(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                DELETE e1
                FROM email_logs e1
                JOIN email_logs e2
                  ON e1.student_id = e2.student_id
                 AND e1.email_type = e2.email_type
                 AND COALESCE(e1.attempt_id, -1) = COALESCE(e2.attempt_id, -1)
                 AND e1.id > e2.id
                """)) {
            stmt.executeUpdate();
        }
    }

    private void addColumnIfMissing(Connection conn, String column, String ddl) throws SQLException {
        if (hasColumn(conn, column)) {
            return;
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
            stmt.executeUpdate();
        }
    }

    private boolean hasColumn(Connection conn, String column) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getColumns(null, null, "email_logs", column)) {
            return rs.next();
        }
    }

    private void dropIndexIfExists(Connection conn, String indexName) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getIndexInfo(conn.getCatalog(), null, "email_logs", false, false)) {
            while (rs.next()) {
                if (indexName.equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                    try (PreparedStatement stmt = conn.prepareStatement("ALTER TABLE email_logs DROP INDEX " + indexName)) {
                        stmt.executeUpdate();
                    }
                    return;
                }
            }
        }
    }
}
