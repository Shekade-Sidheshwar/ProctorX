package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class SettingsDAO {
    public String get(String key, String fallback) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT setting_value FROM system_settings WHERE setting_key = ?")) {
            stmt.setString(1, key);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("setting_value") : fallback;
            }
        }
    }

    public boolean getBoolean(String key, boolean fallback) throws SQLException {
        return Boolean.parseBoolean(get(key, Boolean.toString(fallback)));
    }

    public int getInt(String key, int fallback) throws SQLException {
        try {
            return Integer.parseInt(get(key, Integer.toString(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public JSONArray listAll() throws SQLException {
        JSONArray settings = new JSONArray();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT setting_key, setting_value FROM system_settings ORDER BY setting_key");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                settings.put(new JSONObject()
                        .put("key", rs.getString("setting_key"))
                        .put("value", rs.getString("setting_value")));
            }
        }
        return settings;
    }

    public void set(String key, String value) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO system_settings (setting_key, setting_value)
                     VALUES (?, ?)
                     ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)
                     """)) {
            stmt.setString(1, key);
            stmt.setString(2, value);
            stmt.executeUpdate();
        }
    }
}
