package com.proctorx.dao;

import com.proctorx.model.User;
import com.proctorx.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

public class UserDAO {

    public User findByEmail(String email) throws SQLException {
        ensureIsActiveColumn();
        String sql = "SELECT id, name, email, password_hash, role, is_active, created_at FROM users WHERE email = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public User findById(int id) throws SQLException {
        ensureIsActiveColumn();
        String sql = "SELECT id, name, email, password_hash, role, is_active, created_at FROM users WHERE id = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public int save(User user) throws SQLException {
        ensureIsActiveColumn();
        String sql = "INSERT INTO users (name, email, password_hash, role, is_active) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, user.getName());
            stmt.setString(2, user.getEmail());
            stmt.setString(3, user.getPasswordHash());
            stmt.setString(4, user.getRole());
            stmt.setBoolean(5, user.isActive());
            int affected = stmt.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating user failed, no rows affected.");
            }
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    int userId = generatedKeys.getInt(1);
                    user.setId(userId);
                    return userId;
                } else {
                    throw new SQLException("Creating user failed, no ID obtained.");
                }
            }
        }
    }

    public boolean isActive(int id) throws SQLException {
        ensureIsActiveColumn();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT is_active FROM users WHERE id = ?")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getBoolean("is_active");
            }
        }
    }

    public boolean activateUser(int id) throws SQLException {
        return setActive(id, true);
    }

    public boolean deactivateUser(int id) throws SQLException {
        return setActive(id, false);
    }

    public boolean changeRole(int id, String newRole) throws SQLException {
        String normalizedRole = normalizeRole(newRole);
        ensureIsActiveColumn();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE users SET role = ? WHERE id = ?")) {
            stmt.setString(1, normalizedRole);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updatePassword(int userId, String hashedPassword) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
            stmt.setString(1, hashedPassword);
            stmt.setInt(2, userId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteUser(int id) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                updateIfColumnExists(conn, "exams", "teacher_id",
                        "UPDATE exams SET teacher_id = NULL WHERE teacher_id = ?", id);
                updateIfColumnExists(conn, "questions", "bank_owner_id",
                        "UPDATE questions SET bank_owner_id = NULL WHERE bank_owner_id = ?", id);
                updateIfColumnExists(conn, "audit_log", "user_id",
                        "UPDATE audit_log SET user_id = NULL WHERE user_id = ?", id);
                updateIfColumnExists(conn, "exam_reattempt_grants", "granted_by",
                        "UPDATE exam_reattempt_grants SET granted_by = NULL WHERE granted_by = ?", id);
                updateIfColumnExists(conn, "password_reset_tokens", "user_id",
                        "DELETE FROM password_reset_tokens WHERE user_id = ?", id);
                updateIfColumnExists(conn, "email_logs", "student_id",
                        "DELETE FROM email_logs WHERE student_id = ?", id);
                updateIfTableExists(conn, "proctoring_logs", """
                        DELETE pl
                        FROM proctoring_logs pl
                        JOIN exam_attempts ea ON ea.id = pl.attempt_id
                        WHERE ea.student_id = ?
                        """, id);
                updateIfTableExists(conn, "student_answers", """
                        DELETE sa
                        FROM student_answers sa
                        JOIN exam_attempts ea ON ea.id = sa.attempt_id
                        WHERE ea.student_id = ?
                        """, id);
                updateIfColumnExists(conn, "certificates", "student_id",
                        "DELETE FROM certificates WHERE student_id = ?", id);
                updateIfColumnExists(conn, "exam_reattempt_grants", "student_id",
                        "DELETE FROM exam_reattempt_grants WHERE student_id = ?", id);
                updateIfColumnExists(conn, "exam_attempts", "student_id",
                        "DELETE FROM exam_attempts WHERE student_id = ?", id);
                int deleted = update(conn, "DELETE FROM users WHERE id = ?", id);
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return deleted > 0;
            } catch (SQLException e) {
                conn.rollback();
                conn.setAutoCommit(previousAutoCommit);
                throw e;
            }
        }
    }

    public boolean hasActiveAttempts(int id) throws SQLException {
        String sql = "SELECT 1 FROM exam_attempts WHERE student_id = ? AND status = 'IN_PROGRESS' LIMIT 1";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean hasAttempts(int id) throws SQLException {
        String sql = "SELECT 1 FROM exam_attempts WHERE student_id = ? LIMIT 1";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean setActive(int id, boolean active) throws SQLException {
        ensureIsActiveColumn();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE users SET is_active = ? WHERE id = ?")) {
            stmt.setBoolean(1, active);
            stmt.setInt(2, id);
            return stmt.executeUpdate() > 0;
        }
    }

    private int updateIfTableExists(Connection conn, String tableName, String sql, int id) throws SQLException {
        return hasTable(conn, tableName) ? update(conn, sql, id) : 0;
    }

    private int updateIfColumnExists(Connection conn, String tableName, String columnName, String sql, int id) throws SQLException {
        return hasColumn(conn, tableName, columnName) ? update(conn, sql, id) : 0;
    }

    private int update(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate();
        }
    }

    private String normalizeRole(String role) {
        String normalized = role == null ? "" : role.trim().toUpperCase();
        if (!"ADMIN".equals(normalized) && !"TEACHER".equals(normalized) && !"STUDENT".equals(normalized)) {
            throw new IllegalArgumentException("Role must be admin, teacher, or student.");
        }
        return normalized;
    }

    private void ensureIsActiveColumn() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            if (hasColumn(conn, "users", "is_active")) {
                return;
            }
            try (PreparedStatement stmt = conn.prepareStatement("ALTER TABLE users ADD COLUMN is_active TINYINT(1) DEFAULT 1")) {
                stmt.executeUpdate();
            }
        }
    }

    private boolean hasTable(Connection conn, String tableName) throws SQLException {
        String sql = """
                SELECT 1
                FROM information_schema.tables
                WHERE table_schema = DATABASE()
                  AND table_name = ?
                LIMIT 1
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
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

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setName(rs.getString("name"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(rs.getString("role"));
        user.setActive(rs.getBoolean("is_active"));
        Timestamp createdAtTs = rs.getTimestamp("created_at");
        if (createdAtTs != null) {
            user.setCreatedAt(createdAtTs.toLocalDateTime());
        }
        return user;
    }
}
