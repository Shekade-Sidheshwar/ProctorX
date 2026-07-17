package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;

public class AdminDAO {
    private final UserDAO userDAO = new UserDAO();
    private final SubjectDAO subjectDAO = new SubjectDAO();

    public JSONObject dashboard() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            ensureAdminSchema(conn);
            return new JSONObject()
                    .put("users", count(conn, "SELECT COUNT(*) FROM users"))
                    .put("students", count(conn, "SELECT COUNT(*) FROM users WHERE role = 'STUDENT'"))
                    .put("teachers", count(conn, "SELECT COUNT(*) FROM users WHERE role = 'TEACHER'"))
                    .put("exams", count(conn, "SELECT COUNT(*) FROM exams"))
                    .put("attempts", count(conn, "SELECT COUNT(*) FROM exam_attempts WHERE status <> 'IN_PROGRESS'"))
                    .put("certificates", count(conn, "SELECT COUNT(*) FROM certificates"))
                    .put("failedEmails", count(conn, "SELECT COUNT(*) FROM email_logs WHERE status = 'FAILED'"));
        }
    }

    public JSONArray listUsers() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            ensureAdminSchema(conn);
        }
        String sql = """
                SELECT u.id, u.name, u.email, u.role, u.is_active, u.created_at,
                       EXISTS(SELECT 1 FROM exam_attempts ea WHERE ea.student_id = u.id) AS has_attempts,
                       EXISTS(SELECT 1 FROM exam_attempts ea WHERE ea.student_id = u.id AND ea.status = 'IN_PROGRESS') AS has_active_attempts
                FROM users u
                ORDER BY u.created_at DESC
                LIMIT 100
                """;
        JSONArray users = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                users.put(new JSONObject()
                        .put("id", rs.getInt("id"))
                        .put("name", rs.getString("name"))
                        .put("email", rs.getString("email"))
                        .put("role", rs.getString("role"))
                        .put("active", rs.getBoolean("is_active"))
                        .put("hasAttempts", rs.getBoolean("has_attempts"))
                        .put("hasActiveAttempts", rs.getBoolean("has_active_attempts"))
                        .put("createdAt", timestampString(rs, "created_at")));
            }
        }
        return users;
    }

    public JSONArray listExams() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            ensureAdminSchema(conn);
        }
        String sql = """
                SELECT e.id, e.title, e.subject_id, e.custom_subject_name, s.subject_name,
                       e.total_marks, e.pass_marks, e.is_published, e.created_at, u.name AS teacher_name,
                       COUNT(CASE WHEN ea.status <> 'IN_PROGRESS' THEN 1 END) AS completed_attempts
                FROM exams e
                LEFT JOIN users u ON u.id = e.teacher_id
                LEFT JOIN subjects s ON s.id = e.subject_id
                LEFT JOIN exam_attempts ea ON ea.exam_id = e.id
                GROUP BY e.id, e.title, e.subject_id, e.custom_subject_name, s.subject_name,
                         e.total_marks, e.pass_marks, e.is_published, e.created_at, u.name
                ORDER BY e.created_at DESC
                LIMIT 100
                """;
        JSONArray exams = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                exams.put(new JSONObject()
                        .put("id", rs.getInt("id"))
                        .put("title", rs.getString("title"))
                        .put("teacherName", rs.getString("teacher_name"))
                        .put("subjectId", rs.getObject("subject_id") == null ? JSONObject.NULL : rs.getInt("subject_id"))
                        .put("customSubjectName", rs.getString("custom_subject_name") == null ? JSONObject.NULL : rs.getString("custom_subject_name"))
                        .put("subjectName", rs.getString("subject_name") != null
                                ? rs.getString("subject_name")
                                : rs.getString("custom_subject_name") == null ? JSONObject.NULL : rs.getString("custom_subject_name"))
                        .put("totalMarks", rs.getInt("total_marks"))
                        .put("passMarks", rs.getInt("pass_marks"))
                        .put("published", rs.getBoolean("is_published"))
                        .put("completedAttempts", rs.getInt("completed_attempts"))
                        .put("createdAt", timestampString(rs, "created_at")));
            }
        }
        return exams;
    }

    private int count(Connection conn, String sql) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private void ensureAdminSchema(Connection conn) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS exams (
                      id INT AUTO_INCREMENT PRIMARY KEY,
                      title VARCHAR(255) NOT NULL,
                      description TEXT,
                      subject_id INT NULL,
                      custom_subject_name VARCHAR(150) NULL,
                      teacher_id INT,
                      duration_minutes INT NOT NULL DEFAULT 60,
                      total_marks INT NOT NULL DEFAULT 0,
                      pass_marks INT NOT NULL DEFAULT 0,
                      start_time DATETIME,
                      end_time DATETIME,
                      is_published BOOLEAN NOT NULL DEFAULT FALSE,
                      shuffle_questions BOOLEAN NOT NULL DEFAULT FALSE,
                      created_at DATETIME DEFAULT CURRENT_TIMESTAMP
                    ) ENGINE=InnoDB
                    """);
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS exam_attempts (
                      id INT AUTO_INCREMENT PRIMARY KEY,
                      student_id INT NOT NULL,
                      exam_id INT NOT NULL,
                      start_time DATETIME DEFAULT CURRENT_TIMESTAMP,
                      end_time DATETIME,
                      score DECIMAL(6,2) DEFAULT 0,
                      status ENUM('IN_PROGRESS','SUBMITTED','AUTO_SUBMITTED','ABANDONED') NOT NULL DEFAULT 'IN_PROGRESS',
                      reattempt_grant_id BIGINT NULL,
                      question_order TEXT
                    ) ENGINE=InnoDB
                    """);
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS certificates (
                      id INT AUTO_INCREMENT PRIMARY KEY,
                      student_id INT NOT NULL,
                      exam_id INT NOT NULL,
                      attempt_id INT NOT NULL,
                      file_path VARCHAR(500) NOT NULL,
                      certificate_code VARCHAR(64) NULL UNIQUE,
                      issued_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      is_valid TINYINT(1) NOT NULL DEFAULT 1
                    ) ENGINE=InnoDB
                    """);
            stmt.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS email_logs (
                      id INT AUTO_INCREMENT PRIMARY KEY,
                      student_id INT NOT NULL,
                      email_type VARCHAR(100) NOT NULL,
                      sent_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                      status VARCHAR(50) NOT NULL,
                      attempt_id INT NULL
                    ) ENGINE=InnoDB
                    """);
        }
        addColumnIfMissing(conn, "users", "is_active", "ALTER TABLE users ADD COLUMN is_active TINYINT(1) NOT NULL DEFAULT 1");
        addColumnIfMissing(conn, "users", "created_at", "ALTER TABLE users ADD COLUMN created_at DATETIME DEFAULT CURRENT_TIMESTAMP");
        addColumnIfMissing(conn, "exams", "subject_id", "ALTER TABLE exams ADD COLUMN subject_id INT NULL");
        addColumnIfMissing(conn, "exams", "custom_subject_name", "ALTER TABLE exams ADD COLUMN custom_subject_name VARCHAR(150) NULL");
        addColumnIfMissing(conn, "exams", "total_marks", "ALTER TABLE exams ADD COLUMN total_marks INT NOT NULL DEFAULT 0");
        addColumnIfMissing(conn, "exams", "pass_marks", "ALTER TABLE exams ADD COLUMN pass_marks INT NOT NULL DEFAULT 0");
        addColumnIfMissing(conn, "exams", "is_published", "ALTER TABLE exams ADD COLUMN is_published BOOLEAN NOT NULL DEFAULT FALSE");
        addColumnIfMissing(conn, "exams", "shuffle_questions", "ALTER TABLE exams ADD COLUMN shuffle_questions BOOLEAN NOT NULL DEFAULT FALSE");
        addColumnIfMissing(conn, "exams", "created_at", "ALTER TABLE exams ADD COLUMN created_at DATETIME DEFAULT CURRENT_TIMESTAMP");
        addColumnIfMissing(conn, "exam_attempts", "status",
                "ALTER TABLE exam_attempts ADD COLUMN status ENUM('IN_PROGRESS','SUBMITTED','AUTO_SUBMITTED','ABANDONED') NOT NULL DEFAULT 'IN_PROGRESS'");
        addColumnIfMissing(conn, "exam_attempts", "question_order", "ALTER TABLE exam_attempts ADD COLUMN question_order TEXT");
        addColumnIfMissing(conn, "certificates", "certificate_code", "ALTER TABLE certificates ADD COLUMN certificate_code VARCHAR(64) NULL UNIQUE");
        addColumnIfMissing(conn, "certificates", "is_valid", "ALTER TABLE certificates ADD COLUMN is_valid TINYINT(1) NOT NULL DEFAULT 1");
        ensureEmailLogStudentColumn(conn);
        addColumnIfMissing(conn, "email_logs", "attempt_id", "ALTER TABLE email_logs ADD COLUMN attempt_id INT NULL");
    }

    private void addColumnIfMissing(Connection conn, String tableName, String columnName, String ddl) throws SQLException {
        if (hasColumn(conn, tableName, columnName)) {
            return;
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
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

    private void ensureEmailLogStudentColumn(Connection conn) throws SQLException {
        boolean hasStudentId = hasColumn(conn, "email_logs", "student_id");
        boolean hasUserId = hasColumn(conn, "email_logs", "user_id");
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

    private String timestampString(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? JSONObject.NULL.toString() : timestamp.toLocalDateTime().toString();
    }
}
