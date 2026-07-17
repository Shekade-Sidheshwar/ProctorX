package com.proctorx.service;

import com.proctorx.dao.SettingsDAO;
import org.json.JSONArray;

import java.sql.SQLException;

public class SystemSettingsService {
    private final SettingsDAO settingsDAO = new SettingsDAO();

    public boolean getBoolean(String key, boolean fallback) throws SQLException {
        return settingsDAO.getBoolean(key, fallback);
    }

    public boolean isCertificateEnabled() throws SQLException {
        return getBoolean("certificate_enabled", false);
    }

    public int getInt(String key, int fallback) throws SQLException {
        return settingsDAO.getInt(key, fallback);
    }

    public JSONArray listAll() throws SQLException {
        return settingsDAO.listAll();
    }

    public void set(String key, String value) throws SQLException {
        settingsDAO.set(key, value);
    }
}
