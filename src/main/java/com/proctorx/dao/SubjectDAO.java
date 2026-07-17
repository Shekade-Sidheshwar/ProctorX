package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;

public class SubjectDAO {
    public void ensureSubjectSchema() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            try (PreparedStatement stmt = conn.prepareStatement("""
                    CREATE TABLE IF NOT EXISTS subjects (
                      id INT AUTO_INCREMENT PRIMARY KEY,
                      subject_name VARCHAR(150) NOT NULL,
                      status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      UNIQUE KEY uq_subject_name (subject_name)
                    ) ENGINE=InnoDB
                    """)) {
                stmt.executeUpdate();
            }
            addColumnIfMissing(conn, "exams", "subject_id",
                    "ALTER TABLE exams ADD COLUMN subject_id INT NULL");
            addColumnIfMissing(conn, "exams", "custom_subject_name",
                    "ALTER TABLE exams ADD COLUMN custom_subject_name VARCHAR(150) NULL");
        }
    }

    public JSONArray listSubjects(boolean activeOnly) throws SQLException {
        ensureSubjectSchema();
        String sql = """
                SELECT id, subject_name, status, created_at
                FROM subjects
                %s
                ORDER BY subject_name
                """.formatted(activeOnly ? "WHERE status = 'ACTIVE'" : "");
        JSONArray subjects = new JSONArray();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                subjects.put(subjectJson(rs));
            }
        }
        return subjects;
    }

    public int addSubject(String name) throws SQLException {
        ensureSubjectSchema();
        String normalized = normalizeName(name);
        String sql = "INSERT INTO subjects (subject_name, status) VALUES (?, 'ACTIVE')";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, normalized);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new IllegalArgumentException("A subject with this name already exists.");
        }
        throw new SQLException("Creating subject failed, no ID obtained.");
    }

    public boolean updateSubject(int id, String name, String status) throws SQLException {
        ensureSubjectSchema();
        String normalized = normalizeName(name);
        String normalizedStatus = normalizeStatus(status);
        String sql = "UPDATE subjects SET subject_name = ?, status = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, normalized);
            stmt.setString(2, normalizedStatus);
            stmt.setInt(3, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new IllegalArgumentException("A subject with this name already exists.");
        }
    }

    public boolean deactivateSubject(int id) throws SQLException {
        ensureSubjectSchema();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE subjects SET status = 'INACTIVE' WHERE id = ?")) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean activeSubjectExists(int id) throws SQLException {
        ensureSubjectSchema();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM subjects WHERE id = ? AND status = 'ACTIVE'")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void addColumnIfMissing(Connection conn, String tableName, String columnName, String alterSql) throws SQLException {
        if (hasColumn(conn, tableName, columnName)) {
            return;
        }
        try (PreparedStatement stmt = conn.prepareStatement(alterSql)) {
            stmt.executeUpdate();
        }
    }

    private boolean hasColumn(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = """
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = ?
                  AND column_name = ?
                LIMIT 1
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            stmt.setString(2, columnName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private String normalizeName(String name) {
        String normalized = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (normalized.isBlank()) {
            throw new IllegalArgumentException("Subject name is required.");
        }
        if (normalized.length() > 150) {
            throw new IllegalArgumentException("Subject name must be 150 characters or less.");
        }
        return normalized;
    }

    private String normalizeStatus(String status) {
        String normalized = status == null ? "ACTIVE" : status.trim().toUpperCase();
        if (!"ACTIVE".equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw new IllegalArgumentException("Subject status must be ACTIVE or INACTIVE.");
        }
        return normalized;
    }

    private JSONObject subjectJson(ResultSet rs) throws SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new JSONObject()
                .put("id", rs.getInt("id"))
                .put("subjectName", rs.getString("subject_name"))
                .put("status", rs.getString("status"))
                .put("createdAt", createdAt == null ? JSONObject.NULL : createdAt.toLocalDateTime().toString());
    }
}
