package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONObject;
import org.json.JSONArray;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class CertificateDAO {
    private static final DateTimeFormatter ISSUE_DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMMM yyyy");

    public CertificateRecord getCertificateById(int id) throws SQLException {
        ensureCertificateSchema();
        String sql = """
                SELECT c.id, c.student_id, c.exam_id, c.attempt_id, c.file_path, c.issued_at,
                       e.title AS exam_title, e.total_marks, e.pass_marks, ea.score
                FROM certificates c
                JOIN exams e ON e.id = c.exam_id
                JOIN exam_attempts ea ON ea.id = c.attempt_id
                WHERE c.id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public CertificateRecord getCertificateByStudentAndExam(int studentId, int examId) throws SQLException {
        ensureCertificateSchema();
        String sql = """
                SELECT c.id, c.student_id, c.exam_id, c.attempt_id, c.file_path, c.issued_at,
                       e.title AS exam_title, e.total_marks, e.pass_marks, ea.score
                FROM certificates c
                JOIN exams e ON e.id = c.exam_id
                JOIN exam_attempts ea ON ea.id = c.attempt_id
                WHERE c.student_id = ? AND c.exam_id = ?
                ORDER BY c.issued_at DESC
                LIMIT 1
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public CertificateRecord getCertificateByAttempt(int attemptId) throws SQLException {
        ensureCertificateSchema();
        String sql = """
                SELECT c.id, c.student_id, c.exam_id, c.attempt_id, c.file_path, c.issued_at,
                       e.title AS exam_title, e.total_marks, e.pass_marks, ea.score
                FROM certificates c
                JOIN exams e ON e.id = c.exam_id
                JOIN exam_attempts ea ON ea.id = c.attempt_id
                WHERE c.attempt_id = ?
                ORDER BY c.issued_at DESC
                LIMIT 1
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public JSONArray listRecent(int limit) throws SQLException {
        ensureCertificateSchema();
        String sql = """
                SELECT c.id, c.student_id, c.exam_id, c.attempt_id, c.file_path, c.issued_at,
                       e.title AS exam_title, e.total_marks, e.pass_marks, ea.score,
                       u.name AS student_name, u.email AS student_email,
                       teacher.name AS teacher_name
                FROM certificates c
                JOIN users u ON u.id = c.student_id
                JOIN exams e ON e.id = c.exam_id
                LEFT JOIN users teacher ON teacher.id = e.teacher_id
                JOIN exam_attempts ea ON ea.id = c.attempt_id
                JOIN (
                    SELECT attempt_id, MIN(id) AS id
                    FROM certificates
                    GROUP BY attempt_id
                ) unique_c ON unique_c.id = c.id
                ORDER BY c.issued_at DESC
                LIMIT ?
                """;
        JSONArray certificates = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, Math.max(1, Math.min(limit, 200)));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    certificates.put(certificateJson(rs));
                }
            }
        }
        return certificates;
    }

    public JSONObject verify(int certificateId) throws SQLException {
        ensureCertificateSchema();
        String sql = """
                SELECT c.id, c.student_id, c.exam_id, c.attempt_id, c.file_path, c.issued_at,
                       e.title AS exam_title, e.total_marks, e.pass_marks, ea.score,
                       u.name AS student_name, u.email AS student_email,
                       teacher.name AS teacher_name
                FROM certificates c
                JOIN users u ON u.id = c.student_id
                JOIN exams e ON e.id = c.exam_id
                LEFT JOIN users teacher ON teacher.id = e.teacher_id
                JOIN exam_attempts ea ON ea.id = c.attempt_id
                WHERE c.id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, certificateId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? certificateJson(rs).put("valid", true) : null;
            }
        }
    }

    public void saveOrUpdate(int studentId, int examId, int attemptId, String filePath) throws SQLException {
        ensureCertificateSchema();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("""
                     INSERT INTO certificates (student_id, exam_id, attempt_id, file_path, certificate_code, is_valid)
                     VALUES (?, ?, ?, ?, ?, TRUE)
                     ON DUPLICATE KEY UPDATE file_path = VALUES(file_path), issued_at = CURRENT_TIMESTAMP, is_valid = TRUE
                     """)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, examId);
            stmt.setInt(3, attemptId);
            stmt.setString(4, filePath);
            stmt.setString(5, UUID.randomUUID().toString());
            stmt.executeUpdate();
        }
    }

    public void updateFilePath(int id, String filePath) throws SQLException {
        ensureCertificateSchema();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE certificates SET file_path = ?, issued_at = CURRENT_TIMESTAMP WHERE id = ?")) {
            stmt.setString(1, filePath);
            stmt.setInt(2, id);
            stmt.executeUpdate();
        }
    }

    public JSONObject getStudentCertificateData(int studentId, int attemptId, String authorizedBy) throws SQLException {
        ensureCertificateSchema();
        String sql = """
                SELECT c.id, c.certificate_code, c.issued_at, c.is_valid,
                       u.name AS student_name,
                       e.title AS exam_title, e.total_marks, e.pass_marks,
                       COALESCE(s.subject_name, e.custom_subject_name) AS subject_name,
                       ea.score, ea.status
                FROM certificates c
                JOIN users u ON u.id = c.student_id
                JOIN exams e ON e.id = c.exam_id
                LEFT JOIN subjects s ON s.id = e.subject_id
                JOIN exam_attempts ea ON ea.id = c.attempt_id
                WHERE c.student_id = ? AND c.attempt_id = ?
                ORDER BY c.issued_at DESC
                LIMIT 1
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next() || !rs.getBoolean("is_valid") || "IN_PROGRESS".equalsIgnoreCase(rs.getString("status"))) {
                    return null;
                }
                int totalMarks = rs.getInt("total_marks");
                double score = Math.min(rs.getDouble("score"), totalMarks);
                int passMarks = rs.getInt("pass_marks");
                boolean passed = score >= passMarks;
                if (!passed) {
                    return null;
                }
                Timestamp issuedAt = rs.getTimestamp("issued_at");
                String code = rs.getString("certificate_code");
                if (code == null || code.isBlank()) {
                    code = "PX-" + rs.getInt("id");
                }
                return new JSONObject()
                        .put("studentName", rs.getString("student_name"))
                        .put("examTitle", rs.getString("exam_title"))
                        .put("subjectName", rs.getString("subject_name") == null ? JSONObject.NULL : rs.getString("subject_name"))
                        .put("score", score)
                        .put("totalMarks", totalMarks)
                        .put("passMarks", passMarks)
                        .put("passed", true)
                        .put("issueDate", formatIssueDate(issuedAt))
                        .put("certificateId", code)
                        .put("authorizedBy", authorizedBy == null || authorizedBy.isBlank() ? "Controller of Examinations" : authorizedBy);
            }
        }
    }

    public JSONObject toJson(CertificateRecord certificate) {
        if (certificate == null) {
            return null;
        }
        return new JSONObject()
                .put("id", certificate.id())
                .put("studentId", certificate.studentId())
                .put("examId", certificate.examId())
                .put("attemptId", certificate.attemptId())
                .put("examTitle", certificate.examTitle())
                .put("filePath", certificate.filePath())
                .put("issuedAt", certificate.issuedAt());
    }

    private CertificateRecord map(ResultSet rs) throws SQLException {
        Timestamp issuedAt = rs.getTimestamp("issued_at");
        return new CertificateRecord(
                rs.getInt("id"),
                rs.getInt("student_id"),
                rs.getInt("exam_id"),
                rs.getInt("attempt_id"),
                rs.getString("file_path"),
                issuedAt == null ? null : issuedAt.toLocalDateTime().toString(),
                rs.getString("exam_title"),
                rs.getInt("total_marks"),
                rs.getInt("pass_marks"),
                rs.getDouble("score"));
    }

    private JSONObject certificateJson(ResultSet rs) throws SQLException {
        Timestamp issuedAt = rs.getTimestamp("issued_at");
        int totalMarks = rs.getInt("total_marks");
        double score = Math.min(rs.getDouble("score"), totalMarks);
        int passMarks = rs.getInt("pass_marks");
        return new JSONObject()
                .put("id", rs.getInt("id"))
                .put("studentId", rs.getInt("student_id"))
                .put("studentName", rs.getString("student_name"))
                .put("studentEmail", rs.getString("student_email"))
                .put("examId", rs.getInt("exam_id"))
                .put("attemptId", rs.getInt("attempt_id"))
                .put("examTitle", rs.getString("exam_title"))
                .put("teacherName", rs.getString("teacher_name") == null ? JSONObject.NULL : rs.getString("teacher_name"))
                .put("score", score)
                .put("totalMarks", totalMarks)
                .put("passMarks", passMarks)
                .put("passed", score >= passMarks)
                .put("filePath", rs.getString("file_path"))
                .put("issuedAt", issuedAt == null ? JSONObject.NULL : issuedAt.toLocalDateTime().toString());
    }

    private String formatIssueDate(Timestamp issuedAt) {
        LocalDateTime date = issuedAt == null ? LocalDateTime.now() : issuedAt.toLocalDateTime();
        return ISSUE_DATE_FORMAT.format(date);
    }

    private void ensureCertificateSchema() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            createTableIfMissing(conn);
            addColumnIfMissing(conn, "certificate_code", "ALTER TABLE certificates ADD COLUMN certificate_code VARCHAR(64) NULL UNIQUE");
            addColumnIfMissing(conn, "is_valid", "ALTER TABLE certificates ADD COLUMN is_valid TINYINT(1) NOT NULL DEFAULT 1");
            backfillCertificateCodes(conn);
            deleteDuplicateAttemptRows(conn);
            addIndexIfMissing(conn, "ux_certificates_attempt", "ALTER TABLE certificates ADD UNIQUE INDEX ux_certificates_attempt (attempt_id)");
        }
    }

    private void createTableIfMissing(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                CREATE TABLE IF NOT EXISTS certificates (
                  id INT AUTO_INCREMENT PRIMARY KEY,
                  student_id INT NOT NULL,
                  exam_id INT NOT NULL,
                  attempt_id INT NOT NULL,
                  file_path VARCHAR(500) NOT NULL,
                  certificate_code VARCHAR(64) NULL UNIQUE,
                  issued_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                  is_valid TINYINT(1) NOT NULL DEFAULT 1,
                  FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE,
                  FOREIGN KEY (exam_id) REFERENCES exams(id) ON DELETE CASCADE,
                  FOREIGN KEY (attempt_id) REFERENCES exam_attempts(id) ON DELETE CASCADE
                ) ENGINE=InnoDB
                """)) {
            stmt.executeUpdate();
        }
    }

    private void addColumnIfMissing(Connection conn, String column, String ddl) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getColumns(null, null, "certificates", column)) {
            if (rs.next()) {
                return;
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
            stmt.executeUpdate();
        }
    }

    private void backfillCertificateCodes(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                UPDATE certificates
                SET certificate_code = CONCAT('PX-', id)
                WHERE certificate_code IS NULL OR certificate_code = ''
                """)) {
            stmt.executeUpdate();
        }
    }

    private void deleteDuplicateAttemptRows(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                DELETE c1
                FROM certificates c1
                JOIN certificates c2
                  ON c1.attempt_id = c2.attempt_id
                 AND c1.id > c2.id
                """)) {
            stmt.executeUpdate();
        }
    }

    private void addIndexIfMissing(Connection conn, String indexName, String ddl) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getIndexInfo(conn.getCatalog(), null, "certificates", false, false)) {
            while (rs.next()) {
                if (indexName.equalsIgnoreCase(rs.getString("INDEX_NAME"))) {
                    return;
                }
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
            stmt.executeUpdate();
        }
    }

    public record CertificateRecord(
            int id,
            int studentId,
            int examId,
            int attemptId,
            String filePath,
            String issuedAt,
            String examTitle,
            int totalMarks,
            int passMarks,
            double score) {
        public boolean passed() {
            return score >= passMarks;
        }
    }
}
