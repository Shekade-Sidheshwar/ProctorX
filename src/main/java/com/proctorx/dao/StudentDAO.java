package com.proctorx.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;

import com.proctorx.dao.CertificateDAO.CertificateRecord;
import com.proctorx.service.CertificateService;
import com.proctorx.service.ResultNotificationService;
import com.proctorx.util.DBUtil;

public class StudentDAO {
    // StudentDAO contains the database logic for the student exam lifecycle:
    // list exams, start attempts, save answers, submit, show results, and prepare certificates.
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a");

    private final SettingsDAO settingsDAO = new SettingsDAO();
    private final SubjectDAO subjectDAO = new SubjectDAO();
    private final CertificateDAO certificateDAO = new CertificateDAO();
    private final CertificateService certificateService = new CertificateService();
    private final ResultNotificationService resultNotificationService = new ResultNotificationService();
    private final ReattemptGrantDAO reattemptGrantDAO = new ReattemptGrantDAO();

    public JSONArray listAvailableExams(int studentId) throws SQLException {
        // Shows published exams that the student has not attempted yet, plus
        // active re-attempt grants from teachers.
        subjectDAO.ensureSubjectSchema();
        reattemptGrantDAO.ensureSchema();
        ensureShuffleSchema();
        String sql = """
                SELECT e.id, e.title, e.description, e.subject_id, e.custom_subject_name, s.subject_name,
                       e.duration_minutes, e.total_marks, e.pass_marks, e.start_time, e.end_time,
                       g.id AS reattempt_grant_id, g.new_start_time AS reattempt_start_time,
                       g.new_end_time AS reattempt_end_time
                FROM exams e
                LEFT JOIN subjects s ON s.id = e.subject_id
                LEFT JOIN exam_reattempt_grants g
                  ON g.exam_id = e.id AND g.student_id = ? AND g.status = 'ACTIVE'
                WHERE e.is_published = TRUE
                  AND (g.id IS NOT NULL OR NOT EXISTS (
                    SELECT 1 FROM exam_attempts ea
                    WHERE ea.exam_id = e.id AND ea.student_id = ?
                  ))
                ORDER BY COALESCE(g.new_start_time, e.start_time) IS NULL,
                         COALESCE(g.new_start_time, e.start_time), e.created_at DESC
                """;
        JSONArray exams = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject exam = examJson(rs);
                    Timestamp reattemptStart = rs.getTimestamp("reattempt_start_time");
                    Timestamp reattemptEnd = rs.getTimestamp("reattempt_end_time");
                    boolean isReattempt = rs.getObject("reattempt_grant_id") != null;
                    exam.put("isReattempt", isReattempt);
                    exam.put("reattemptStartTime", isReattempt ? timestampString(rs, "reattempt_start_time") : JSONObject.NULL);
                    exam.put("reattemptEndTime", isReattempt ? timestampString(rs, "reattempt_end_time") : JSONObject.NULL);
                    addTimeStatus(exam,
                            isReattempt ? reattemptStart : rs.getTimestamp("start_time"),
                            isReattempt ? reattemptEnd : rs.getTimestamp("end_time"));
                    exams.put(exam);
                }
            }
        }
        return exams;
    }

    public JSONObject startExam(int studentId, int examId) throws SQLException {
        // Validates schedule, blocks duplicate attempts, creates an IN_PROGRESS
        // attempt, and returns questions without correct answers.
        subjectDAO.ensureSubjectSchema();
        reattemptGrantDAO.ensureSchema();
        ensureShuffleSchema();
        String examSql = """
                SELECT e.id, e.title, e.description, e.subject_id, e.custom_subject_name, s.subject_name,
                       e.duration_minutes, e.total_marks, e.pass_marks, e.start_time, e.end_time,
                       e.shuffle_questions,
                       g.id AS reattempt_grant_id, g.new_start_time AS reattempt_start_time,
                       g.new_end_time AS reattempt_end_time
                FROM exams e
                LEFT JOIN subjects s ON s.id = e.subject_id
                LEFT JOIN exam_reattempt_grants g
                  ON g.exam_id = e.id AND g.student_id = ? AND g.status = 'ACTIVE'
                WHERE e.id = ? AND e.is_published = TRUE
                """;
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                JSONObject exam;
                Integer grantId = null;
                boolean shuffleQuestions = false;
                try (PreparedStatement stmt = conn.prepareStatement(examSql)) {
                    stmt.setInt(1, studentId);
                    stmt.setInt(2, examId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return null;
                        }
                        grantId = rs.getObject("reattempt_grant_id") == null ? null : rs.getInt("reattempt_grant_id");
                        String scheduleError = grantId == null
                                ? scheduleError(rs.getTimestamp("start_time"), rs.getTimestamp("end_time"))
                                : scheduleError(rs.getTimestamp("reattempt_start_time"), rs.getTimestamp("reattempt_end_time"));
                        if (scheduleError != null) {
                            throw new IllegalStateException(scheduleError);
                        }
                        shuffleQuestions = rs.getBoolean("shuffle_questions");
                        exam = examJson(rs);
                        exam.put("isReattempt", grantId != null);
                        exam.put("reattemptStartTime", grantId == null ? JSONObject.NULL : timestampString(rs, "reattempt_start_time"));
                        exam.put("reattemptEndTime", grantId == null ? JSONObject.NULL : timestampString(rs, "reattempt_end_time"));
                    }
                }

                Integer existingAttemptId = existingAttemptId(conn, studentId, examId, grantId);
                if (existingAttemptId != null) {
                    if (existingInProgressAttempt(conn, existingAttemptId, grantId)) {
                        appendMissingQuestionIds(conn, existingAttemptId, examId);
                        exam.put("questions", listExamQuestions(conn, examId, existingAttemptId, false));
                        exam.put("settings", settingsJson());
                        JSONObject payload = new JSONObject();
                        payload.put("attemptId", existingAttemptId);
                        payload.put("exam", exam);
                        conn.commit();
                        return payload;
                    }
                    throw new IllegalStateException("You have already attempted this exam.");
                }

                int attemptId = createAttempt(conn, studentId, examId, grantId);
                if (shuffleQuestions) {
                    saveShuffledQuestionOrder(conn, attemptId, examId);
                }
                exam.put("questions", listExamQuestions(conn, examId, attemptId, false));
                exam.put("settings", settingsJson());
                JSONObject payload = new JSONObject();
                payload.put("attemptId", attemptId);
                payload.put("exam", exam);
                conn.commit();
                return payload;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public JSONArray listAttempts(int studentId) throws SQLException {
        // Builds the "Past Attempts" table on the student dashboard.
        subjectDAO.ensureSubjectSchema();
        String sql = """
                SELECT ea.id, ea.exam_id, e.title, e.subject_id, e.custom_subject_name, s.subject_name,
                       e.total_marks, e.pass_marks, ea.start_time, ea.end_time, ea.score, ea.status
                FROM exam_attempts ea
                JOIN exams e ON e.id = ea.exam_id
                LEFT JOIN subjects s ON s.id = e.subject_id
                WHERE ea.student_id = ?
                ORDER BY ea.start_time DESC
                """;
        JSONArray attempts = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject attempt = new JSONObject();
                    attempt.put("attemptId", rs.getInt("id"));
                    attempt.put("examId", rs.getInt("exam_id"));
                    attempt.put("title", rs.getString("title"));
                    attempt.put("subjectName", rs.getString("subject_name") != null
                            ? rs.getString("subject_name")
                            : rs.getString("custom_subject_name") == null ? JSONObject.NULL : rs.getString("custom_subject_name"));
                    attempt.put("totalMarks", rs.getInt("total_marks"));
                    attempt.put("passMarks", rs.getInt("pass_marks"));
                    attempt.put("startTime", timestampString(rs, "start_time"));
                    attempt.put("endTime", timestampString(rs, "end_time"));
                    attempt.put("score", rs.getDouble("score"));
                    attempt.put("status", rs.getString("status"));
                    attempt.put("passed", rs.getDouble("score") >= rs.getInt("pass_marks"));
                    enrichCertificate(attempt, studentId, rs.getInt("id"), rs.getInt("exam_id"), false);
                    attempts.put(attempt);
                }
            }
        }
        return attempts;
    }

    public boolean saveAnswer(int studentId, int attemptId, int questionId, String selectedOption) throws SQLException {
        // Auto-save behavior: insert the first answer or update the existing
        // answer for the same question.
        if (!ownsInProgressAttempt(studentId, attemptId)) {
            return false;
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (!questionBelongsToAttempt(conn, attemptId, questionId)) {
                return false;
            }
            Integer answerId = findAnswerId(conn, attemptId, questionId);
            if (answerId == null) {
                try (PreparedStatement stmt = conn.prepareStatement("""
                        INSERT INTO student_answers (attempt_id, question_id, selected_option)
                        VALUES (?, ?, ?)
                        """)) {
                    stmt.setInt(1, attemptId);
                    stmt.setInt(2, questionId);
                    stmt.setString(3, selectedOption);
                    stmt.executeUpdate();
                }
            } else {
                try (PreparedStatement stmt = conn.prepareStatement("""
                        UPDATE student_answers SET selected_option = ? WHERE id = ?
                        """)) {
                    stmt.setString(1, selectedOption);
                    stmt.setInt(2, answerId);
                    stmt.executeUpdate();
                }
            }
            return true;
        }
    }

    public JSONObject submitAttempt(int studentId, int attemptId, JSONArray answers) throws SQLException {
        // Final submission stores any remaining answers, calculates score, marks
        // the attempt complete, and triggers result email/certificate logic.
        if (!ownsInProgressAttempt(studentId, attemptId)) {
            return null;
        }
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                for (int i = 0; i < answers.length(); i++) {
                    JSONObject answer = answers.getJSONObject(i);
                    saveAnswerInConnection(conn, attemptId, answer.getInt("questionId"), answer.optString("selectedOption", null));
                }
                String status = attemptPastEndTime(conn, studentId, attemptId) ? "AUTO_SUBMITTED" : "SUBMITTED";
                double score = finishAttempt(conn, studentId, attemptId, status);
                conn.commit();
                resultNotificationService.afterResultEvaluated(studentId, attemptId);
                return new JSONObject().put("attemptId", attemptId).put("score", score);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public JSONObject autoSubmitAttempt(int studentId, int attemptId) throws SQLException {
        // Used by proctoring or timer logic when the system submits on behalf of the student.
        if (!ownsInProgressAttempt(studentId, attemptId)) {
            return null;
        }
        try (Connection conn = DBUtil.getConnection()) {
            double score = finishAttempt(conn, studentId, attemptId, "AUTO_SUBMITTED");
            resultNotificationService.afterResultEvaluated(studentId, attemptId);
            return new JSONObject().put("attemptId", attemptId).put("score", score);
        }
    }

    public boolean ownsAttempt(int studentId, int attemptId) throws SQLException {
        String sql = "SELECT 1 FROM exam_attempts WHERE id = ? AND student_id = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public JSONObject getResult(int studentId, int attemptId) throws SQLException {
        // Returns the result page data: score, pass/fail, certificate status,
        // and per-question answer review.
        subjectDAO.ensureSubjectSchema();
        reattemptGrantDAO.ensureSchema();
        if (!resultVisible()) {
            return new JSONObject().put("visible", false);
        }
        String sql = """
                SELECT ea.id, ea.exam_id, e.title, e.subject_id, e.custom_subject_name, s.subject_name,
                       e.total_marks, e.pass_marks, ea.score, ea.status, ea.reattempt_grant_id
                FROM exam_attempts ea
                JOIN exams e ON e.id = ea.exam_id
                LEFT JOIN subjects s ON s.id = e.subject_id
                WHERE ea.id = ? AND ea.student_id = ? AND ea.status <> 'IN_PROGRESS'
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                JSONObject result = new JSONObject();
                result.put("visible", true);
                result.put("attemptId", rs.getInt("id"));
                result.put("examId", rs.getInt("exam_id"));
                result.put("title", rs.getString("title"));
                result.put("subjectName", rs.getString("subject_name") != null
                        ? rs.getString("subject_name")
                        : rs.getString("custom_subject_name") == null ? JSONObject.NULL : rs.getString("custom_subject_name"));
                result.put("totalMarks", rs.getInt("total_marks"));
                result.put("passMarks", rs.getInt("pass_marks"));
                result.put("score", rs.getDouble("score"));
                result.put("status", rs.getString("status"));
                result.put("passed", rs.getDouble("score") >= rs.getInt("pass_marks"));
                result.put("isReattempt", rs.getObject("reattempt_grant_id") != null);
                enrichCertificate(result, studentId, attemptId, rs.getInt("exam_id"), true);
                result.put("answers", listAttemptAnswers(conn, attemptId));
                return result;
            }
        }
    }

    public JSONObject getCertificate(int studentId, int attemptId) throws SQLException {
        // Generates certificate on demand if enabled and the student passed.
        if (!settingsDAO.getBoolean("certificate_enabled", false)) {
            return null;
        }
        JSONObject attempt = getCertificateAttemptStatus(studentId, attemptId);
        if (attempt == null || !attempt.optBoolean("passed", false)) {
            return null;
        }
        CertificateRecord certificate = certificateDAO.getCertificateByAttempt(attemptId);
        if (certificate == null) {
            try {
                certificateService.generateForAttempt(studentId, attemptId);
            } catch (Exception e) {
                throw new SQLException("Unable to generate certificate.", e);
            }
        }
        String authorizedBy = settingsDAO.get("certificate_authorized_by", "Controller of Examinations");
        return certificateDAO.getStudentCertificateData(studentId, attemptId, authorizedBy);
    }

    private void enrichCertificate(JSONObject payload, int studentId, int attemptId, int examId, boolean prepareIfMissing) throws SQLException {
        // Adds certificate metadata to result/attempt payloads so the UI knows
        // whether to show Download, Preparing, or nothing.
        boolean enabled = settingsDAO.getBoolean("certificate_enabled", false);
        payload.put("certificateEnabled", enabled);
        if (!enabled || !payload.optBoolean("passed", false)) {
            return;
        }

        CertificateRecord certificate = certificateDAO.getCertificateByAttempt(attemptId);
        if (certificate == null) {
            certificate = certificateDAO.getCertificateByStudentAndExam(studentId, examId);
        }
        if (certificate != null) {
            payload.put("certificateId", certificate.id());
            payload.put("certificateReady", true);
            return;
        }

        payload.put("certificateReady", false);
        if (prepareIfMissing) {
            Thread thread = new Thread(() -> {
                try {
                    certificateService.generateForAttempt(studentId, attemptId);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }, "proctorx-certificate-prepare-" + attemptId);
            thread.setDaemon(true);
            thread.start();
        }
    }

    private JSONObject getCertificateAttemptStatus(int studentId, int attemptId) throws SQLException {
        String sql = """
                SELECT ea.score, ea.status, e.pass_marks
                FROM exam_attempts ea
                JOIN exams e ON e.id = ea.exam_id
                WHERE ea.id = ? AND ea.student_id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next() || "IN_PROGRESS".equalsIgnoreCase(rs.getString("status"))) {
                    return null;
                }
                return new JSONObject()
                        .put("passed", rs.getDouble("score") >= rs.getInt("pass_marks"));
            }
        }
    }

    private int createAttempt(Connection conn, int studentId, int examId, Integer grantId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                INSERT INTO exam_attempts (student_id, exam_id, status, reattempt_grant_id)
                VALUES (?, ?, 'IN_PROGRESS', ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, examId);
            if (grantId == null) {
                stmt.setNull(3, java.sql.Types.BIGINT);
            } else {
                stmt.setInt(3, grantId);
            }
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Creating attempt failed, no ID obtained.");
    }

    private JSONArray listExamQuestions(Connection conn, int examId, boolean includeCorrect) throws SQLException {
        return listExamQuestions(conn, examId, null, includeCorrect);
    }

    private JSONArray listExamQuestions(Connection conn, int examId, Integer attemptId, boolean includeCorrect) throws SQLException {
        // Correct answers are hidden during the exam and included only for result review.
        String sql = attemptId == null
                ? """
                  SELECT id, question_text, option_a, option_b, option_c, option_d, correct_option, marks
                  FROM questions
                  WHERE exam_id = ?
                  ORDER BY id
                  """
                : """
                  SELECT q.id, q.question_text, q.option_a, q.option_b, q.option_c, q.option_d,
                         q.correct_option, q.marks, sa.selected_option
                  FROM questions q
                  LEFT JOIN student_answers sa ON sa.question_id = q.id AND sa.attempt_id = ?
                  WHERE q.exam_id = ?
                  ORDER BY q.id
                  """;
        JSONArray questions = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (attemptId == null) {
                stmt.setInt(1, examId);
            } else {
                stmt.setInt(1, attemptId);
                stmt.setInt(2, examId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject question = questionJson(rs, includeCorrect);
                    if (attemptId != null) {
                        String selected = rs.getString("selected_option");
                        question.put("selectedOption", selected == null ? JSONObject.NULL : selected);
                    }
                    questions.put(question);
                }
            }
        }
        if (attemptId != null) {
            JSONArray storedOrder = questionOrder(conn, attemptId);
            if (storedOrder != null) {
                return orderedQuestions(questions, storedOrder);
            }
        }
        return questions;
    }

    private JSONArray listAttemptAnswers(Connection conn, int attemptId) throws SQLException {
        String sql = """
                SELECT q.id, q.question_text, q.option_a, q.option_b, q.option_c, q.option_d,
                       q.correct_option, q.marks, sa.selected_option
                FROM questions q
                JOIN exam_attempts ea ON ea.exam_id = q.exam_id
                LEFT JOIN student_answers sa ON sa.question_id = q.id AND sa.attempt_id = ea.id
                WHERE ea.id = ?
                ORDER BY q.id
                """;
        JSONArray answers = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject answer = questionJson(rs, true);
                    String selected = rs.getString("selected_option");
                    answer.put("selectedOption", selected == null ? JSONObject.NULL : selected);
                    answer.put("isCorrect", selected != null && selected.equalsIgnoreCase(rs.getString("correct_option")));
                    answers.put(answer);
                }
            }
        }
        return answers;
    }

    private void saveAnswerInConnection(Connection conn, int attemptId, int questionId, String selectedOption) throws SQLException {
        if (!questionBelongsToAttempt(conn, attemptId, questionId)) {
            return;
        }
        Integer answerId = findAnswerId(conn, attemptId, questionId);
        if (answerId == null) {
            try (PreparedStatement stmt = conn.prepareStatement("""
                    INSERT INTO student_answers (attempt_id, question_id, selected_option)
                    VALUES (?, ?, ?)
                    """)) {
                stmt.setInt(1, attemptId);
                stmt.setInt(2, questionId);
                stmt.setString(3, selectedOption);
                stmt.executeUpdate();
            }
        } else {
            try (PreparedStatement stmt = conn.prepareStatement("UPDATE student_answers SET selected_option = ? WHERE id = ?")) {
                stmt.setString(1, selectedOption);
                stmt.setInt(2, answerId);
                stmt.executeUpdate();
            }
        }
    }

    private double calculateScore(Connection conn, int attemptId) throws SQLException {
        // Scores each question by comparing the selected option with the correct option.
        String sql = """
                SELECT COALESCE(SUM(question_score), 0) AS score
                FROM (
                    SELECT q.id,
                           CASE
                               WHEN MAX(CASE
                                   WHEN UPPER(sa.selected_option) = UPPER(q.correct_option) THEN 1
                                   ELSE 0
                               END) = 1 THEN q.marks
                               ELSE 0
                           END AS question_score
                    FROM questions q
                    JOIN exam_attempts ea ON ea.exam_id = q.exam_id
                    LEFT JOIN student_answers sa ON sa.question_id = q.id AND sa.attempt_id = ea.id
                    WHERE ea.id = ?
                    GROUP BY q.id, q.marks
                ) scored_questions
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getDouble("score") : 0;
            }
        }
    }

    private double finishAttempt(Connection conn, int studentId, int attemptId, String status) throws SQLException {
        // Saves final score/status and closes the attempt with an end_time.
        double score = calculateScore(conn, attemptId);
        try (PreparedStatement stmt = conn.prepareStatement("""
                UPDATE exam_attempts
                SET score = ?, status = ?, end_time = CURRENT_TIMESTAMP
                WHERE id = ? AND student_id = ?
                """)) {
            stmt.setDouble(1, score);
            stmt.setString(2, status);
            stmt.setInt(3, attemptId);
            stmt.setInt(4, studentId);
            stmt.executeUpdate();
        }
        markReattemptGrantUsed(conn, studentId, attemptId);
        return score;
    }

    private boolean ownsInProgressAttempt(int studentId, int attemptId) throws SQLException {
        String sql = "SELECT 1 FROM exam_attempts WHERE id = ? AND student_id = ? AND status = 'IN_PROGRESS'";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean questionBelongsToAttempt(Connection conn, int attemptId, int questionId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT 1
                FROM questions q
                JOIN exam_attempts ea ON ea.exam_id = q.exam_id
                WHERE ea.id = ? AND q.id = ?
                """)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, questionId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Integer findAnswerId(Connection conn, int attemptId, int questionId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT id FROM student_answers WHERE attempt_id = ? AND question_id = ? LIMIT 1
                """)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, questionId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt("id") : null;
            }
        }
    }

    private boolean resultVisible() throws SQLException {
        return settingsDAO.getBoolean("result_visible", true);
    }

    private boolean attemptPastEndTime(Connection conn, int studentId, int attemptId) throws SQLException {
        String sql = """
                SELECT COALESCE(g.new_end_time, e.end_time) AS effective_end_time
                FROM exam_attempts ea
                JOIN exams e ON e.id = ea.exam_id
                LEFT JOIN exam_reattempt_grants g ON g.id = ea.reattempt_grant_id
                WHERE ea.id = ? AND ea.student_id = ?
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                Timestamp end = rs.getTimestamp("effective_end_time");
                return end != null && LocalDateTime.now().isAfter(end.toLocalDateTime());
            }
        }
    }

    private JSONObject settingsJson() throws SQLException {
        return new JSONObject()
                .put("cameraEnabled", settingsDAO.getBoolean("camera_enabled", false))
                .put("maxWarnings", settingsDAO.getInt("max_warnings", 3))
                .put("autoSubmitEnabled", settingsDAO.getBoolean("auto_submit_enabled", true));
    }

    private void saveShuffledQuestionOrder(Connection conn, int attemptId, int examId) throws SQLException {
        List<Integer> questionIds = questionIds(conn, examId);
        Collections.shuffle(questionIds, new Random(attemptId));
        JSONArray order = new JSONArray();
        for (Integer questionId : questionIds) {
            order.put(questionId);
        }
        try (PreparedStatement stmt = conn.prepareStatement("UPDATE exam_attempts SET question_order = ? WHERE id = ?")) {
            stmt.setString(1, order.toString());
            stmt.setInt(2, attemptId);
            stmt.executeUpdate();
        }
    }

    private void appendMissingQuestionIds(Connection conn, int attemptId, int examId) throws SQLException {
        JSONArray order = questionOrder(conn, attemptId);
        if (order == null) {
            return;
        }
        boolean changed = false;
        for (Integer questionId : questionIds(conn, examId)) {
            if (!containsQuestion(order, questionId)) {
                order.put(questionId);
                changed = true;
            }
        }
        if (changed) {
            try (PreparedStatement stmt = conn.prepareStatement("UPDATE exam_attempts SET question_order = ? WHERE id = ? AND status = 'IN_PROGRESS'")) {
                stmt.setString(1, order.toString());
                stmt.setInt(2, attemptId);
                stmt.executeUpdate();
            }
        }
    }

    private List<Integer> questionIds(Connection conn, int examId) throws SQLException {
        List<Integer> questionIds = new ArrayList<>();
        try (PreparedStatement stmt = conn.prepareStatement("""
                SELECT id
                FROM questions
                WHERE exam_id = ? AND COALESCE(in_bank, 0) = 0
                ORDER BY id
                """)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    questionIds.add(rs.getInt("id"));
                }
            }
        }
        return questionIds;
    }

    private JSONArray questionOrder(Connection conn, int attemptId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT question_order FROM exam_attempts WHERE id = ?")) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String value = rs.getString("question_order");
                if (value == null || value.isBlank()) {
                    return null;
                }
                try {
                    return new JSONArray(value);
                } catch (Exception e) {
                    System.err.println("Invalid questionOrder for attemptId=" + attemptId + ", falling back to default order.");
                    return null;
                }
            }
        }
    }

    private JSONArray orderedQuestions(JSONArray questions, JSONArray storedOrder) {
        Map<Integer, Integer> positions = new HashMap<>();
        for (int i = 0; i < storedOrder.length(); i++) {
            positions.put(storedOrder.optInt(i, -1), i);
        }
        List<JSONObject> sorted = new ArrayList<>();
        for (int i = 0; i < questions.length(); i++) {
            sorted.add(questions.getJSONObject(i));
        }
        sorted.sort((left, right) -> {
            int leftPosition = positions.getOrDefault(left.optInt("id"), Integer.MAX_VALUE);
            int rightPosition = positions.getOrDefault(right.optInt("id"), Integer.MAX_VALUE);
            if (leftPosition != rightPosition) {
                return Integer.compare(leftPosition, rightPosition);
            }
            return Integer.compare(left.optInt("id"), right.optInt("id"));
        });
        JSONArray ordered = new JSONArray();
        for (JSONObject question : sorted) {
            ordered.put(question);
        }
        return ordered;
    }

    private boolean containsQuestion(JSONArray order, int questionId) {
        for (int i = 0; i < order.length(); i++) {
            if (order.optInt(i, -1) == questionId) {
                return true;
            }
        }
        return false;
    }

    private Integer existingAttemptId(Connection conn, int studentId, int examId, Integer grantId) throws SQLException {
        String sql = grantId == null
                ? """
                  SELECT id FROM exam_attempts
                  WHERE student_id = ? AND exam_id = ? AND reattempt_grant_id IS NULL
                  ORDER BY status = 'IN_PROGRESS' DESC, id DESC
                  LIMIT 1
                  """
                : """
                  SELECT id FROM exam_attempts
                  WHERE student_id = ? AND exam_id = ? AND reattempt_grant_id = ?
                  ORDER BY status = 'IN_PROGRESS' DESC, id DESC
                  LIMIT 1
                  """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            stmt.setInt(2, examId);
            if (grantId != null) {
                stmt.setInt(3, grantId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt("id") : null;
            }
        }
    }

    private boolean existingInProgressAttempt(Connection conn, int attemptId, Integer grantId) throws SQLException {
        String sql = grantId == null
                ? """
                  SELECT 1 FROM exam_attempts
                  WHERE id = ? AND reattempt_grant_id IS NULL AND status = 'IN_PROGRESS'
                  """
                : """
                  SELECT 1 FROM exam_attempts
                  WHERE id = ? AND reattempt_grant_id = ? AND status = 'IN_PROGRESS'
                  """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            if (grantId != null) {
                stmt.setInt(2, grantId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void markReattemptGrantUsed(Connection conn, int studentId, int attemptId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("""
                UPDATE exam_reattempt_grants g
                JOIN exam_attempts ea ON ea.reattempt_grant_id = g.id
                SET g.status = 'USED'
                WHERE ea.id = ? AND ea.student_id = ? AND g.status = 'ACTIVE'
                """)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, studentId);
            stmt.executeUpdate();
        }
    }

    private String scheduleError(Timestamp startTimestamp, Timestamp endTimestamp) {
        LocalDateTime now = LocalDateTime.now();
        if (startTimestamp != null && now.isBefore(startTimestamp.toLocalDateTime())) {
            return "This exam hasn't started yet. It opens at " + DISPLAY_TIME.format(startTimestamp.toLocalDateTime()) + ".";
        }
        if (endTimestamp != null && now.isAfter(endTimestamp.toLocalDateTime())) {
            return "This exam has closed. It ended at " + DISPLAY_TIME.format(endTimestamp.toLocalDateTime()) + ".";
        }
        return null;
    }

    private void addTimeStatus(JSONObject exam, Timestamp startTimestamp, Timestamp endTimestamp) {
        // Converts database start/end times into UI-friendly status labels and
        // the startAllowed flag used by the Start button.
        LocalDateTime now = LocalDateTime.now();
        if (startTimestamp != null && now.isBefore(startTimestamp.toLocalDateTime())) {
            exam.put("timeStatus", "UPCOMING");
            exam.put("timeStatusLabel", "Opens " + DISPLAY_TIME.format(startTimestamp.toLocalDateTime()));
            exam.put("startAllowed", false);
            return;
        }
        if (endTimestamp != null && now.isAfter(endTimestamp.toLocalDateTime())) {
            exam.put("timeStatus", "CLOSED");
            exam.put("timeStatusLabel", "Closed");
            exam.put("startAllowed", false);
            return;
        }
        exam.put("timeStatus", "OPEN");
        exam.put("timeStatusLabel", "Open now");
        exam.put("startAllowed", true);
    }

    private JSONObject examJson(ResultSet rs) throws SQLException {
        JSONObject exam = new JSONObject();
        exam.put("id", rs.getInt("id"));
        exam.put("title", rs.getString("title"));
        exam.put("description", rs.getString("description"));
        String subjectName = rsHasColumn(rs, "subject_name") && rs.getString("subject_name") != null
                ? rs.getString("subject_name")
                : rsHasColumn(rs, "custom_subject_name") ? rs.getString("custom_subject_name") : null;
        exam.put("subjectName", subjectName == null ? JSONObject.NULL : subjectName);
        exam.put("durationMinutes", rs.getInt("duration_minutes"));
        exam.put("totalMarks", rs.getInt("total_marks"));
        exam.put("passMarks", rs.getInt("pass_marks"));
        if (rsHasColumn(rs, "shuffle_questions")) {
            exam.put("shuffleQuestions", rs.getBoolean("shuffle_questions"));
        }
        exam.put("startTime", timestampString(rs, "start_time"));
        exam.put("endTime", timestampString(rs, "end_time"));
        return exam;
    }

    private JSONObject questionJson(ResultSet rs, boolean includeCorrect) throws SQLException {
        JSONObject question = new JSONObject();
        question.put("id", rs.getInt("id"));
        question.put("questionText", rs.getString("question_text"));
        question.put("optionA", rs.getString("option_a"));
        question.put("optionB", rs.getString("option_b"));
        question.put("optionC", rs.getString("option_c"));
        question.put("optionD", rs.getString("option_d"));
        question.put("marks", rs.getInt("marks"));
        question.put("options", new JSONArray()
                .put(new JSONObject().put("id", "A").put("label", "A").put("text", rs.getString("option_a")))
                .put(new JSONObject().put("id", "B").put("label", "B").put("text", rs.getString("option_b")))
                .put(new JSONObject().put("id", "C").put("label", "C").put("text", rs.getString("option_c")))
                .put(new JSONObject().put("id", "D").put("label", "D").put("text", rs.getString("option_d"))));
        if (includeCorrect) {
            question.put("correctOption", rs.getString("correct_option"));
        }
        return question;
    }

    private String timestampString(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? JSONObject.NULL.toString() : timestamp.toLocalDateTime().toString();
    }

    private boolean rsHasColumn(ResultSet rs, String column) {
        try {
            rs.findColumn(column);
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private void ensureShuffleSchema() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            addColumnIfMissing(conn, "exams", "shuffle_questions",
                    "ALTER TABLE exams ADD COLUMN shuffle_questions BOOLEAN NOT NULL DEFAULT FALSE");
            addColumnIfMissing(conn, "exam_attempts", "question_order",
                    "ALTER TABLE exam_attempts ADD COLUMN question_order TEXT");
        }
    }

    private void addColumnIfMissing(Connection conn, String tableName, String columnName, String ddl) throws SQLException {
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
                if (rs.next()) {
                    return;
                }
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(ddl)) {
            stmt.executeUpdate();
        }
    }
}
