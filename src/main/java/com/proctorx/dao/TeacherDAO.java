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
import java.sql.Types;

public class TeacherDAO {
    private final QuestionDAO questionDAO = new QuestionDAO();
    private final SubjectDAO subjectDAO = new SubjectDAO();

    public int createExam(int teacherId, JSONObject input) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        ensureShuffleSchema();
        SubjectSelection subject = subjectSelection(input);
        String sql = """
                INSERT INTO exams
                (title, description, subject_id, custom_subject_name, teacher_id, duration_minutes, total_marks, pass_marks, start_time, end_time, shuffle_questions)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, input.optString("title"));
            stmt.setString(2, input.optString("description", ""));
            if (subject.subjectId() == null) {
                stmt.setNull(3, Types.INTEGER);
            } else {
                stmt.setInt(3, subject.subjectId());
            }
            stmt.setString(4, subject.customSubjectName());
            stmt.setInt(5, teacherId);
            stmt.setInt(6, input.optInt("duration_minutes", 60));
            stmt.setInt(7, input.optInt("total_marks", 0));
            stmt.setInt(8, input.optInt("pass_marks", 0));
            setTimestamp(stmt, 9, input.optString("start_time", null));
            setTimestamp(stmt, 10, input.optString("end_time", null));
            stmt.setBoolean(11, input.optBoolean("shuffleQuestions", input.optBoolean("shuffle_questions", false)));
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Creating exam failed, no ID obtained.");
    }

    public JSONArray listExams(int teacherId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        ensureShuffleSchema();
        String sql = """
                SELECT e.id, e.title, e.description, e.subject_id, e.custom_subject_name,
                       s.subject_name, e.duration_minutes, e.total_marks, e.pass_marks,
                       e.start_time, e.end_time, e.is_published, e.shuffle_questions, e.created_at,
                       CASE
                         WHEN e.end_time IS NOT NULL AND e.end_time < CURRENT_TIMESTAMP THEN (
                           SELECT COUNT(*)
                           FROM users u
                           WHERE u.role = 'STUDENT'
                             AND COALESCE(u.is_active, 1) = 1
                             AND NOT EXISTS (
                               SELECT 1 FROM exam_attempts done
                               WHERE done.exam_id = e.id
                                 AND done.student_id = u.id
                                 AND done.status IN ('SUBMITTED','AUTO_SUBMITTED')
                             )
                         )
                         ELSE 0
                       END AS missed_count
                FROM exams e
                LEFT JOIN subjects s ON s.id = e.subject_id
                WHERE e.teacher_id = ?
                ORDER BY e.created_at DESC
                """;
        JSONArray exams = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    exams.put(examJson(rs));
                }
            }
        }
        return exams;
    }

    public JSONObject getExamDetail(int teacherId, int examId) throws SQLException {
        questionDAO.ensureBankColumns();
        subjectDAO.ensureSubjectSchema();
        ensureShuffleSchema();
        String sql = """
                SELECT e.id, e.title, e.description, e.subject_id, e.custom_subject_name,
                       s.subject_name, e.duration_minutes, e.total_marks, e.pass_marks,
                       e.start_time, e.end_time, e.is_published, e.shuffle_questions, e.created_at
                FROM exams e
                LEFT JOIN subjects s ON s.id = e.subject_id
                WHERE e.id = ? AND e.teacher_id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    JSONObject exam = examJson(rs);
                    exam.put("questions", listQuestions(conn, examId));
                    return exam;
                }
            }
        }
        return null;
    }

    public boolean publishExam(int teacherId, int examId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        ensureShuffleSchema();
        String sql = "UPDATE exams SET is_published = TRUE WHERE id = ? AND teacher_id = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateExamMarks(int teacherId, int examId, JSONObject input) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        ensureShuffleSchema();
        JSONObject current = getExamSettingsForUpdate(teacherId, examId);
        if (current == null) {
            return false;
        }
        int currentTotalMarks = current.getInt("totalMarks");
        int currentPassMarks = current.getInt("passMarks");
        int totalMarks = input.has("total_marks") || input.has("totalMarks")
                ? input.optInt("total_marks", input.optInt("totalMarks", currentTotalMarks))
                : currentTotalMarks;
        int passMarks = input.has("pass_marks") || input.has("passMarks")
                ? input.optInt("pass_marks", input.optInt("passMarks", currentPassMarks))
                : currentPassMarks;
        if (totalMarks < 0 || passMarks < 0) {
            throw new IllegalArgumentException("Total marks and pass marks cannot be negative.");
        }
        if (passMarks > totalMarks) {
            throw new IllegalArgumentException("Pass marks cannot be greater than total marks.");
        }
        boolean published = current.getBoolean("published");
        if (published && (totalMarks != currentTotalMarks || passMarks != currentPassMarks)) {
            throw new IllegalArgumentException("Marks cannot be edited after publishing.");
        }
        boolean shuffleQuestions = input.has("shuffleQuestions") || input.has("shuffle_questions")
                ? input.optBoolean("shuffleQuestions", input.optBoolean("shuffle_questions", current.getBoolean("shuffleQuestions")))
                : current.getBoolean("shuffleQuestions");
        String sql = "UPDATE exams SET total_marks = ?, pass_marks = ?, shuffle_questions = ? WHERE id = ? AND teacher_id = ?";
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, totalMarks);
            stmt.setInt(2, passMarks);
            stmt.setBoolean(3, shuffleQuestions);
            stmt.setInt(4, examId);
            stmt.setInt(5, teacherId);
            return stmt.executeUpdate() > 0;
        }
    }

    public int addQuestion(int teacherId, int examId, JSONObject input) throws SQLException {
        questionDAO.ensureBankColumns();
        ensureShuffleSchema();
        if (!ownsExam(teacherId, examId)) {
            return -1;
        }
        String sql = """
                INSERT INTO questions
                (exam_id, question_text, option_a, option_b, option_c, option_d, correct_option, marks, in_bank)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
                """;
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, examId);
            fillQuestionStatement(stmt, input, 2);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int questionId = keys.getInt(1);
                    appendQuestionToInProgressOrders(examId, questionId);
                    return questionId;
                }
            }
        }
        throw new SQLException("Creating question failed, no ID obtained.");
    }

    public boolean updateQuestion(int teacherId, int questionId, JSONObject input) throws SQLException {
        questionDAO.ensureBankColumns();
        String sql = """
                UPDATE questions q
                JOIN exams e ON e.id = q.exam_id
                SET q.question_text = ?, q.option_a = ?, q.option_b = ?, q.option_c = ?,
                    q.option_d = ?, q.correct_option = ?, q.marks = ?
                WHERE q.id = ? AND e.teacher_id = ? AND q.in_bank = 0
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            fillQuestionStatement(stmt, input, 1);
            stmt.setInt(8, questionId);
            stmt.setInt(9, teacherId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteQuestion(int teacherId, int questionId) throws SQLException {
        questionDAO.ensureBankColumns();
        String sql = """
                DELETE q FROM questions q
                JOIN exams e ON e.id = q.exam_id
                WHERE q.id = ? AND e.teacher_id = ? AND q.in_bank = 0
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, questionId);
            stmt.setInt(2, teacherId);
            return stmt.executeUpdate() > 0;
        }
    }

    public JSONArray listResults(int teacherId, int examId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        if (!ownsExam(teacherId, examId)) {
            return null;
        }
        String sql = """
                SELECT ea.id, ea.student_id, u.name, u.email, ea.start_time, ea.end_time,
                       ea.score, ea.status, COALESCE(MAX(pl.warning_count), 0) AS warning_count
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                LEFT JOIN proctoring_logs pl ON pl.attempt_id = ea.id
                WHERE ea.exam_id = ?
                GROUP BY ea.id, ea.student_id, u.name, u.email, ea.start_time, ea.end_time, ea.score, ea.status
                ORDER BY ea.start_time DESC
                """;
        JSONArray results = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject result = new JSONObject();
                    result.put("attemptId", rs.getInt("id"));
                    result.put("studentId", rs.getInt("student_id"));
                    result.put("studentName", rs.getString("name"));
                    result.put("studentEmail", rs.getString("email"));
                    result.put("startTime", timestampString(rs, "start_time"));
                    result.put("endTime", timestampString(rs, "end_time"));
                    result.put("score", rs.getDouble("score"));
                    result.put("status", rs.getString("status"));
                    result.put("warningCount", rs.getInt("warning_count"));
                    results.put(result);
                }
            }
        }
        return results;
    }

    public JSONObject getResultDetail(int teacherId, int examId, int attemptId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        if (!ownsExam(teacherId, examId)) {
            return null;
        }
        JSONObject detail = new JSONObject();
        String attemptSql = """
                SELECT ea.id, ea.student_id, u.name, u.email, ea.start_time, ea.end_time, ea.score, ea.status
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                WHERE ea.id = ? AND ea.exam_id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(attemptSql)) {
            stmt.setInt(1, attemptId);
            stmt.setInt(2, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                detail.put("attemptId", rs.getInt("id"));
                detail.put("studentId", rs.getInt("student_id"));
                detail.put("studentName", rs.getString("name"));
                detail.put("studentEmail", rs.getString("email"));
                detail.put("startTime", timestampString(rs, "start_time"));
                detail.put("endTime", timestampString(rs, "end_time"));
                detail.put("score", rs.getDouble("score"));
                detail.put("status", rs.getString("status"));
            }
            detail.put("answers", listAnswers(conn, attemptId));
            detail.put("proctoringLogs", listLogs(conn, attemptId));
        }
        return detail;
    }

    public JSONObject dashboard(int teacherId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        JSONObject dashboard = new JSONObject();
        try (Connection conn = DBUtil.getConnection()) {
            dashboard.put("totalExams", scalarInt(conn, "SELECT COUNT(*) FROM exams WHERE teacher_id = ?", teacherId));
            dashboard.put("totalStudentsTested", scalarInt(conn, """
                    SELECT COUNT(DISTINCT ea.student_id)
                    FROM exam_attempts ea
                    JOIN exams e ON e.id = ea.exam_id
                    WHERE e.teacher_id = ?
                    """, teacherId));
            dashboard.put("avgScore", scalarDouble(conn, """
                    SELECT COALESCE(AVG(ea.score), 0)
                    FROM exam_attempts ea
                    JOIN exams e ON e.id = ea.exam_id
                    WHERE e.teacher_id = ?
                    """, teacherId));
            dashboard.put("topStudents", topStudents(conn, teacherId));
        }
        return dashboard;
    }

    private JSONObject getExamSettingsForUpdate(int teacherId, int examId) throws SQLException {
        String sql = """
                SELECT total_marks, pass_marks, is_published, shuffle_questions
                FROM exams
                WHERE id = ? AND teacher_id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new JSONObject()
                        .put("totalMarks", rs.getInt("total_marks"))
                        .put("passMarks", rs.getInt("pass_marks"))
                        .put("published", rs.getBoolean("is_published"))
                        .put("shuffleQuestions", rs.getBoolean("shuffle_questions"));
            }
        }
    }

    public void appendQuestionToInProgressOrders(int examId, int questionId) throws SQLException {
        ensureShuffleSchema();
        String selectSql = """
                SELECT id, question_order
                FROM exam_attempts
                WHERE exam_id = ? AND status = 'IN_PROGRESS' AND question_order IS NOT NULL
                """;
        String updateSql = "UPDATE exam_attempts SET question_order = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement select = conn.prepareStatement(selectSql);
             PreparedStatement update = conn.prepareStatement(updateSql)) {
            select.setInt(1, examId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    int attemptId = rs.getInt("id");
                    JSONArray order = parseQuestionOrder(attemptId, rs.getString("question_order"));
                    if (containsQuestion(order, questionId)) {
                        continue;
                    }
                    order.put(questionId);
                    update.setString(1, order.toString());
                    update.setInt(2, attemptId);
                    update.addBatch();
                }
            }
            update.executeBatch();
        }
    }

    public void ensureShuffleSchema() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            addColumnIfMissing(conn, "exams", "shuffle_questions",
                    "ALTER TABLE exams ADD COLUMN shuffle_questions BOOLEAN NOT NULL DEFAULT FALSE");
            addColumnIfMissing(conn, "exam_attempts", "question_order",
                    "ALTER TABLE exam_attempts ADD COLUMN question_order TEXT");
        }
    }

    private boolean ownsExam(int teacherId, int examId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM exams WHERE id = ? AND teacher_id = ?")) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private JSONArray listQuestions(Connection conn, int examId) throws SQLException {
        String sql = """
                SELECT id, question_text, option_a, option_b, option_c, option_d, correct_option, marks, subject_tag
                FROM questions
                WHERE exam_id = ? AND COALESCE(in_bank, 0) = 0
                ORDER BY id
                """;
        JSONArray questions = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    questions.put(questionJson(rs));
                }
            }
        }
        return questions;
    }

    private JSONArray listAnswers(Connection conn, int attemptId) throws SQLException {
        String sql = """
                SELECT q.id AS question_id, q.question_text, q.option_a, q.option_b, q.option_c, q.option_d,
                       q.correct_option, q.marks, sa.selected_option
                FROM student_answers sa
                JOIN questions q ON q.id = sa.question_id
                WHERE sa.attempt_id = ?
                ORDER BY q.id
                """;
        JSONArray answers = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject answer = questionJson(rs);
                    answer.put("questionId", rs.getInt("question_id"));
                    answer.put("selectedOption", rs.getString("selected_option"));
                    answer.put("isCorrect", rs.getString("correct_option") != null
                            && rs.getString("correct_option").equalsIgnoreCase(rs.getString("selected_option")));
                    answers.put(answer);
                }
            }
        }
        return answers;
    }

    private JSONArray listLogs(Connection conn, int attemptId) throws SQLException {
        new ProctoringLogDAO().ensureLogColumns();
        String sql = """
                SELECT id, event_type, event_time, warning_count, detail
                FROM proctoring_logs
                WHERE attempt_id = ?
                ORDER BY event_time DESC
                """;
        JSONArray logs = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, attemptId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject log = new JSONObject();
                    log.put("id", rs.getInt("id"));
                    log.put("eventType", rs.getString("event_type"));
                    log.put("eventTime", timestampString(rs, "event_time"));
                    log.put("warningCount", rs.getInt("warning_count"));
                    log.put("detail", rs.getString("detail"));
                    logs.put(log);
                }
            }
        }
        return logs;
    }

    private JSONArray topStudents(Connection conn, int teacherId) throws SQLException {
        String sql = """
                SELECT u.name, MAX(ea.score) AS score
                FROM exam_attempts ea
                JOIN exams e ON e.id = ea.exam_id
                JOIN users u ON u.id = ea.student_id
                WHERE e.teacher_id = ?
                GROUP BY u.id, u.name
                ORDER BY score DESC
                LIMIT 5
                """;
        JSONArray students = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    JSONObject student = new JSONObject();
                    student.put("name", rs.getString("name"));
                    student.put("score", rs.getDouble("score"));
                    students.put(student);
                }
            }
        }
        return students;
    }

    private JSONObject examJson(ResultSet rs) throws SQLException {
        JSONObject exam = new JSONObject();
        exam.put("id", rs.getInt("id"));
        exam.put("title", rs.getString("title"));
        exam.put("description", rs.getString("description"));
        int subjectId = rsHasColumn(rs, "subject_id") ? rs.getInt("subject_id") : 0;
        exam.put("subjectId", subjectId == 0 || rs.wasNull() ? JSONObject.NULL : subjectId);
        String customSubjectName = rsHasColumn(rs, "custom_subject_name") ? rs.getString("custom_subject_name") : null;
        String subjectTableName = rsHasColumn(rs, "subject_name") ? rs.getString("subject_name") : null;
        exam.put("customSubjectName", customSubjectName == null ? JSONObject.NULL : customSubjectName);
        String subjectName = subjectTableName != null ? subjectTableName : customSubjectName;
        exam.put("subjectName", subjectName == null ? JSONObject.NULL : subjectName);
        exam.put("durationMinutes", rs.getInt("duration_minutes"));
        exam.put("totalMarks", rs.getInt("total_marks"));
        exam.put("passMarks", rs.getInt("pass_marks"));
        exam.put("shuffleQuestions", rsHasColumn(rs, "shuffle_questions") && rs.getBoolean("shuffle_questions"));
        exam.put("startTime", timestampString(rs, "start_time"));
        exam.put("endTime", timestampString(rs, "end_time"));
        exam.put("published", rs.getBoolean("is_published"));
        exam.put("createdAt", timestampString(rs, "created_at"));
        if (rsHasColumn(rs, "missed_count")) {
            exam.put("missedCount", rs.getInt("missed_count"));
        }
        return exam;
    }

    private SubjectSelection subjectSelection(JSONObject input) throws SQLException {
        int subjectId = input.optInt("subject_id", input.optInt("subjectId", -1));
        String customSubjectName = input.optString("custom_subject_name", input.optString("customSubjectName", "")).trim();
        if (subjectId > 0) {
            if (!subjectDAO.activeSubjectExists(subjectId)) {
                throw new IllegalArgumentException("Selected subject is not available.");
            }
            return new SubjectSelection(subjectId, null);
        }
        if (customSubjectName.isBlank()) {
            throw new IllegalArgumentException("Select a subject or enter a custom subject name.");
        }
        if (customSubjectName.length() > 150) {
            throw new IllegalArgumentException("Custom subject name must be 150 characters or less.");
        }
        return new SubjectSelection(null, customSubjectName.replaceAll("\\s+", " "));
    }

    private record SubjectSelection(Integer subjectId, String customSubjectName) {
    }

    private JSONObject questionJson(ResultSet rs) throws SQLException {
        JSONObject question = new JSONObject();
        question.put("id", rsHasColumn(rs, "id") ? rs.getInt("id") : rs.getInt("question_id"));
        question.put("questionText", rs.getString("question_text"));
        question.put("optionA", rs.getString("option_a"));
        question.put("optionB", rs.getString("option_b"));
        question.put("optionC", rs.getString("option_c"));
        question.put("optionD", rs.getString("option_d"));
        question.put("correctOption", rs.getString("correct_option"));
        question.put("correct_option", rs.getString("correct_option"));
        question.put("marks", rs.getInt("marks"));
        if (rsHasColumn(rs, "subject_tag")) {
            question.put("subjectTag", rs.getString("subject_tag"));
            question.put("subject_tag", rs.getString("subject_tag"));
        }
        return question;
    }

    private void fillQuestionStatement(PreparedStatement stmt, JSONObject input, int startIndex) throws SQLException {
        stmt.setString(startIndex, input.optString("question_text"));
        stmt.setString(startIndex + 1, input.optString("option_a"));
        stmt.setString(startIndex + 2, input.optString("option_b"));
        stmt.setString(startIndex + 3, input.optString("option_c", ""));
        stmt.setString(startIndex + 4, input.optString("option_d", ""));
        stmt.setString(startIndex + 5, input.optString("correct_option", "A"));
        stmt.setInt(startIndex + 6, input.optInt("marks", 1));
    }

    private int scalarInt(Connection conn, String sql, int value) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, value);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private double scalarDouble(Connection conn, String sql, int value) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, value);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0;
            }
        }
    }

    private void setTimestamp(PreparedStatement stmt, int index, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            stmt.setTimestamp(index, null);
            return;
        }
        stmt.setTimestamp(index, Timestamp.valueOf(value.replace("T", " ") + (value.length() == 16 ? ":00" : "")));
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

    private JSONArray parseQuestionOrder(int attemptId, String value) {
        try {
            return value == null || value.isBlank() ? new JSONArray() : new JSONArray(value);
        } catch (Exception e) {
            System.err.println("Invalid questionOrder for attemptId=" + attemptId + ", falling back to default order.");
            return new JSONArray();
        }
    }

    private boolean containsQuestion(JSONArray order, int questionId) {
        for (int i = 0; i < order.length(); i++) {
            if (order.optInt(i, -1) == questionId) {
                return true;
            }
        }
        return false;
    }
}
