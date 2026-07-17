package com.proctorx.dao;

import com.proctorx.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class AuditLogDAO {
    public void log(int userId, String action, String details) throws SQLException {
        ensureTable();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO audit_log (user_id, action, details)
                     VALUES (?, ?, ?)
                     """)) {
            stmt.setInt(1, userId);
            stmt.setString(2, action);
            stmt.setString(3, details);
            stmt.executeUpdate();
        }
    }

    private void ensureTable() throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     CREATE TABLE IF NOT EXISTS audit_log (
                       id INT AUTO_INCREMENT PRIMARY KEY,
                       user_id INT,
                       action VARCHAR(100) NOT NULL,
                       details VARCHAR(500),
                       created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                     ) ENGINE=InnoDB
                     """)) {
            stmt.executeUpdate();
        }
    }
}
