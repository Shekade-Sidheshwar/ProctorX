package com.proctorx.service;

import com.proctorx.dao.CertificateDAO;
import com.proctorx.model.Exam;
import com.proctorx.model.Result;
import com.proctorx.model.User;
import com.proctorx.util.DBUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class CertificateService {
    private final CertificateDAO certificateDAO = new CertificateDAO();

    public String generateCertificate(User student, Exam exam, Result result) throws IOException, SQLException {
        Path directory = Path.of("certificates");
        Files.createDirectories(directory);
        Path pdf = directory.resolve("certificate-attempt-" + result.getAttemptId() + ".pdf");
        Files.write(pdf, buildPdf(student, exam, result));
        certificateDAO.saveOrUpdate(student.getId(), exam.getId(), result.getAttemptId(), pdf.toAbsolutePath().toString());
        return pdf.toAbsolutePath().toString();
    }

    public String generateForAttempt(int studentId, int attemptId) throws IOException, SQLException {
        String sql = """
                SELECT u.id AS student_id, u.name, u.email, u.password_hash, u.role, u.created_at,
                       e.id AS exam_id, e.title, e.total_marks, e.pass_marks,
                       ea.id AS attempt_id, ea.score, ea.status
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                JOIN exams e ON e.id = ea.exam_id
                WHERE ea.id = ? AND ea.student_id = ? AND ea.status <> 'IN_PROGRESS'
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            try (var rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Exam exam = new Exam();
                exam.setId(rs.getInt("exam_id"));
                exam.setTitle(rs.getString("title"));
                exam.setTotalMarks(rs.getInt("total_marks"));
                exam.setPassMarks(rs.getInt("pass_marks"));

                Result result = new Result();
                result.setAttemptId(rs.getInt("attempt_id"));
                result.setScore(rs.getDouble("score"));
                result.setStatus(rs.getString("status"));
                result.setPassed(result.getScore() >= exam.getPassMarks());
                if (!result.isPassed()) {
                    return null;
                }

                User student = new User();
                student.setId(rs.getInt("student_id"));
                student.setName(rs.getString("name"));
                student.setEmail(rs.getString("email"));
                student.setPasswordHash(rs.getString("password_hash"));
                student.setRole(rs.getString("role"));
                return generateCertificate(student, exam, result);
            }
        }
    }

    private byte[] buildPdf(User student, Exam exam, Result result) {
        String text = "Certificate of Achievement\\n\\n" +
                "This certifies that " + safe(student.getName()) + "\\n" +
                "has passed " + safe(exam.getTitle()) + "\\n" +
                "with a score of " + String.format("%.2f", result.getScore()) + " / " + exam.getTotalMarks() + ".";
        String stream = "BT /F1 24 Tf 72 720 Td (ProctorX) Tj " +
                "0 -50 Td /F1 18 Tf (Certificate of Achievement) Tj " +
                "0 -45 Td /F1 12 Tf (" + pdfEscape(text).replace("\\n", ") Tj 0 -20 Td (") + ") Tj ET";
        byte[] streamBytes = stream.getBytes(StandardCharsets.US_ASCII);

        String obj1 = "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n";
        String obj2 = "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n";
        String obj3 = "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n";
        String obj4 = "4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n";
        String obj5Header = "5 0 obj << /Length " + streamBytes.length + " >> stream\n";
        String obj5Footer = "\nendstream endobj\n";

        String header = "%PDF-1.4\n";
        String[] objects = {obj1, obj2, obj3, obj4, obj5Header + stream + obj5Footer};
        StringBuilder pdf = new StringBuilder(header);
        int[] offsets = new int[objects.length + 1];
        offsets[0] = 0;
        for (int i = 0; i < objects.length; i++) {
            offsets[i + 1] = pdf.toString().getBytes(StandardCharsets.US_ASCII).length;
            pdf.append(objects[i]);
        }
        int xrefOffset = pdf.toString().getBytes(StandardCharsets.US_ASCII).length;
        pdf.append("xref\n0 6\n0000000000 65535 f \n");
        for (int i = 1; i < offsets.length; i++) {
            pdf.append(String.format("%010d 00000 n \n", offsets[i]));
        }
        pdf.append("trailer << /Size 6 /Root 1 0 R >>\nstartxref\n").append(xrefOffset).append("\n%%EOF");
        return pdf.toString().getBytes(StandardCharsets.US_ASCII);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String pdfEscape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }
}
