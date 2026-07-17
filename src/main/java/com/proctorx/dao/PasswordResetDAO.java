package com.proctorx.dao;

import com.proctorx.util.DBUtil;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.UUID;

public class PasswordResetDAO {
    private static final SecureRandom RANDOM = new SecureRandom();

    public PasswordResetToken createToken(int userId) throws SQLException {
        ensureTable();
        String token = UUID.randomUUID().toString().replace("-", "");
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO password_reset_tokens (user_id, token, otp_code, expires_at)
                     VALUES (?, ?, ?, DATE_ADD(NOW(), INTERVAL 1 HOUR))
                     """, PreparedStatement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, userId);
            stmt.setString(2, token);
            stmt.setString(3, otp);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                int id = keys.next() ? keys.getInt(1) : -1;
                return new PasswordResetToken(id, userId, token, otp, null);
            }
        }
    }

    public PasswordResetToken getValidToken(String token) throws SQLException {
        ensureTable();
        String sql = """
                SELECT id, user_id, token, otp_code, expires_at
                FROM password_reset_tokens
                WHERE token = ? AND used = 0 AND expires_at > NOW()
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, token);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public PasswordResetToken getValidToken(String token, String otpCode) throws SQLException {
        PasswordResetToken resetToken = getValidToken(token);
        if (resetToken == null || otpCode == null || !resetToken.otpCode().equals(otpCode.trim())) {
            return null;
        }
        return resetToken;
    }

    public void markUsed(int tokenId) throws SQLException {
        ensureTable();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE password_reset_tokens SET used = 1 WHERE id = ?")) {
            stmt.setInt(1, tokenId);
            stmt.executeUpdate();
        }
    }

    private PasswordResetToken map(ResultSet rs) throws SQLException {
        return new PasswordResetToken(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("token"),
                rs.getString("otp_code"),
                rs.getTimestamp("expires_at") == null ? null : rs.getTimestamp("expires_at").toLocalDateTime());
    }

    private void ensureTable() throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     CREATE TABLE IF NOT EXISTS password_reset_tokens (
                       id INT AUTO_INCREMENT PRIMARY KEY,
                       user_id INT NOT NULL,
                       token VARCHAR(64) NOT NULL UNIQUE,
                       otp_code VARCHAR(10) NOT NULL,
                       expires_at DATETIME NOT NULL,
                       used TINYINT(1) DEFAULT 0,
                       created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                     ) ENGINE=InnoDB
                     """)) {
            stmt.executeUpdate();
        }
        try (Connection conn = DBUtil.getConnection()) {
            addColumnIfMissing(conn, "otp_code", "ALTER TABLE password_reset_tokens ADD COLUMN otp_code VARCHAR(10) NOT NULL DEFAULT ''");
        }
    }

    private void addColumnIfMissing(Connection conn, String column, String ddl) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getColumns(null, null, "password_reset_tokens", column)) {
            if (rs.next()) {
                return;
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
            stmt.executeUpdate();
        }
    }

    public record PasswordResetToken(int id, int userId, String token, String otpCode, LocalDateTime expiresAt) {
    }
}
