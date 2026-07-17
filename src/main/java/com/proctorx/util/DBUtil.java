package com.proctorx.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DBUtil {
    private static HikariDataSource dataSource;

    private DBUtil() {
    }

    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }

    public static synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            dataSource = null;
        }
    }

    private static synchronized HikariDataSource getDataSource() throws SQLException {
        if (dataSource != null && !dataSource.isClosed()) {
            return dataSource;
        }
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl());
        config.setUsername(System.getenv().getOrDefault("PROCTORX_DB_USER", "root"));
        config.setPassword(System.getenv().getOrDefault("PROCTORX_DB_PASSWORD", ""));
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);

        try {
            dataSource = new HikariDataSource(config);
            return dataSource;
        } catch (RuntimeException e) {
            throw new SQLException("Unable to initialize database connection pool.", e);
        }
    }

    private static String jdbcUrl() {
        String url = System.getenv().getOrDefault(
                "PROCTORX_JDBC_URL",
                "jdbc:mysql://localhost:3306/proctorx_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true");
        if (url.contains("allowPublicKeyRetrieval=")) {
            return url;
        }
        return url + (url.contains("?") ? "&" : "?") + "allowPublicKeyRetrieval=true";
    }
}
