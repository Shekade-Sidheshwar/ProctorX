package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class QuestionDAO {
    public JSONArray getBankQuestions(int teacherId) throws SQLException {
        ensureBankColumns();
        String sql = """
                SELECT id, question_text, option_a, option_b, option_c, option_d, correct_option, marks, subject_tag
                FROM questions
                WHERE in_bank = 1 AND bank_owner_id = ?
                ORDER BY id DESC
                """;
        JSONArray questions = new JSONArray();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    questions.put(questionJson(rs));
                }
            }
        }
        return questions;
    }

    public int addToBank(int teacherId, JSONObject input) throws SQLException {
        ensureBankColumns();
        String sql = """
                INSERT INTO questions
                (exam_id, question_text, option_a, option_b, option_c, option_d, correct_option, marks, in_bank, bank_owner_id, subject_tag)
                VALUES (NULL, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)
                """;
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            fill(stmt, input, 1);
            stmt.setInt(8, teacherId);
            stmt.setString(9, input.optString("subject_tag", ""));
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Creating bank question failed, no ID obtained.");
    }

    public int importFromBank(int teacherId, int bankQuestionId, int examId) throws SQLException {
        ensureBankColumns();
        if (!ownsExam(teacherId, examId)) {
            return -1;
        }
        String sql = """
                INSERT INTO questions
                (exam_id, question_text, option_a, option_b, option_c, option_d, correct_option, marks, in_bank, bank_owner_id, subject_tag, source_bank_question_id)
                SELECT ?, question_text, option_a, option_b, option_c, option_d, correct_option, marks, 0, NULL, subject_tag, id
                FROM questions
                WHERE id = ? AND in_bank = 1 AND bank_owner_id = ?
                """;
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, bankQuestionId);
            stmt.setInt(3, teacherId);
            if (stmt.executeUpdate() == 0) {
                return -1;
            }
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) {
                    return -1;
                }
                int questionId = keys.getInt(1);
                new TeacherDAO().appendQuestionToInProgressOrders(examId, questionId);
                return questionId;
            }
        }
    }

    public boolean saveToBank(int questionId, int teacherId) throws SQLException {
        ensureBankColumns();
        String sql = """
                INSERT INTO questions
                (exam_id, question_text, option_a, option_b, option_c, option_d, correct_option, marks, in_bank, bank_owner_id, subject_tag, source_bank_question_id)
                SELECT NULL, q.question_text, q.option_a, q.option_b, q.option_c, q.option_d, q.correct_option, q.marks, 1, ?, q.subject_tag, NULL
                FROM questions q
                JOIN exams e ON e.id = q.exam_id
                WHERE q.id = ? AND e.teacher_id = ?
                """;
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, teacherId);
            stmt.setInt(2, questionId);
            stmt.setInt(3, teacherId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteBankQuestion(int teacherId, int bankQuestionId) throws SQLException {
        ensureBankColumns();
        if (isCopiedToLiveExam(bankQuestionId)) {
            return false;
        }
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM questions WHERE id = ? AND in_bank = 1 AND bank_owner_id = ?")) {
            stmt.setInt(1, bankQuestionId);
            stmt.setInt(2, teacherId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean isCopiedToLiveExam(int bankQuestionId) throws SQLException {
        ensureBankColumns();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM questions WHERE source_bank_question_id = ? AND in_bank = 0 LIMIT 1")) {
            stmt.setInt(1, bankQuestionId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean ownsExam(int teacherId, int examId) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM exams WHERE id = ? AND teacher_id = ?")) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void ensureBankColumns() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            addColumnIfMissing(conn, "in_bank", "ALTER TABLE questions ADD COLUMN in_bank TINYINT(1) DEFAULT 0");
            addColumnIfMissing(conn, "bank_owner_id", "ALTER TABLE questions ADD COLUMN bank_owner_id INT NULL");
            addColumnIfMissing(conn, "subject_tag", "ALTER TABLE questions ADD COLUMN subject_tag VARCHAR(100)");
            addColumnIfMissing(conn, "source_bank_question_id", "ALTER TABLE questions ADD COLUMN source_bank_question_id INT NULL");
            try (PreparedStatement stmt = conn.prepareStatement("ALTER TABLE questions MODIFY exam_id INT NULL")) {
                stmt.executeUpdate();
            } catch (SQLException ignored) {
                // Already nullable or constrained by the current database engine.
            }
        }
    }

    private void addColumnIfMissing(Connection conn, String column, String ddl) throws SQLException {
        String sql = """
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = 'questions'
                  AND column_name = ?
                LIMIT 1
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, column);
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

    private void fill(PreparedStatement stmt, JSONObject input, int start) throws SQLException {
        stmt.setString(start, input.optString("question_text"));
        stmt.setString(start + 1, input.optString("option_a"));
        stmt.setString(start + 2, input.optString("option_b"));
        stmt.setString(start + 3, input.optString("option_c", ""));
        stmt.setString(start + 4, input.optString("option_d", ""));
        stmt.setString(start + 5, input.optString("correct_option", "A"));
        stmt.setInt(start + 6, input.optInt("marks", 1));
    }

    private JSONObject questionJson(ResultSet rs) throws SQLException {
        return new JSONObject()
                .put("id", rs.getInt("id"))
                .put("questionText", rs.getString("question_text"))
                .put("question_text", rs.getString("question_text"))
                .put("optionA", rs.getString("option_a"))
                .put("option_a", rs.getString("option_a"))
                .put("optionB", rs.getString("option_b"))
                .put("option_b", rs.getString("option_b"))
                .put("optionC", rs.getString("option_c"))
                .put("option_c", rs.getString("option_c"))
                .put("optionD", rs.getString("option_d"))
                .put("option_d", rs.getString("option_d"))
                .put("correctOption", rs.getString("correct_option"))
                .put("correct_option", rs.getString("correct_option"))
                .put("marks", rs.getInt("marks"))
                .put("subjectTag", rs.getString("subject_tag"))
                .put("subject_tag", rs.getString("subject_tag"));
    }
}
