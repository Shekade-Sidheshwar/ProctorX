package com.proctorx.service;

import com.proctorx.model.Exam;
import com.proctorx.model.Result;
import com.proctorx.model.User;
import com.proctorx.util.DBUtil;
import com.proctorx.util.EmailUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ResultNotificationService {
    private final SystemSettingsService settingsService = new SystemSettingsService();
    private final CertificateService certificateService = new CertificateService();

    public void afterResultEvaluated(int studentId, int attemptId) {
        try {
            boolean resultEmailEnabled = settingsService.getBoolean("result_email_enabled", false);
            boolean certificateEnabled = settingsService.getBoolean("certificate_enabled", false);
            boolean certificateEmailEnabled = settingsService.getBoolean("certificate_email_enabled", false);
            AttemptContext context = loadAttemptContext(studentId, attemptId);
            if (context == null) {
                return;
            }
            if (resultEmailEnabled) {
                Thread emailThread = new Thread(
                        () -> EmailUtil.sendResultEmail(context.student(), context.exam(), context.result()),
                        "proctorx-result-email-" + attemptId);
                emailThread.setDaemon(true);
                emailThread.start();
            }
            if (certificateEnabled && context.result().isPassed()) {
                Thread certificateThread = new Thread(() -> {
                    try {
                        String pdfPath = certificateService.generateCertificate(context.student(), context.exam(), context.result());
                        if (certificateEmailEnabled) {
                            EmailUtil.sendCertificateEmail(context.student(), context.exam(), pdfPath, attemptId);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }, "proctorx-certificate-" + attemptId);
                certificateThread.setDaemon(true);
                certificateThread.start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private AttemptContext loadAttemptContext(int studentId, int attemptId) throws Exception {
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
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                User student = new User(
                        rs.getInt("student_id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("password_hash"),
                        rs.getString("role"),
                        rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toLocalDateTime());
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
                return new AttemptContext(student, exam, result);
            }
        }
    }

    private record AttemptContext(User student, Exam exam, Result result) {
    }
}
