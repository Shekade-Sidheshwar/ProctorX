package com.proctorx.dao;

import com.proctorx.model.ResultExportRow;
import com.proctorx.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class ResultDAO {
    public List<ResultExportRow> getResultsByExam(int examId) throws SQLException {
        String sql = """
                SELECT e.title, u.name, u.email, ea.score, e.total_marks,
                       CASE WHEN ea.score >= e.pass_marks THEN 'Pass' ELSE 'Fail' END AS pass_fail,
                       ea.end_time
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                JOIN exams e ON e.id = ea.exam_id
                WHERE ea.exam_id = ? AND ea.status <> 'IN_PROGRESS'
                ORDER BY ea.end_time DESC, u.name
                """;
        List<ResultExportRow> results = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp endTime = rs.getTimestamp("end_time");
                    results.add(new ResultExportRow(
                            rs.getString("title"),
                            rs.getString("name"),
                            rs.getString("email"),
                            rs.getDouble("score"),
                            rs.getInt("total_marks"),
                            rs.getString("pass_fail"),
                            endTime == null ? "" : endTime.toLocalDateTime().toString()));
                }
            }
        }
        return results;
    }

    public boolean teacherOwnsExam(int teacherId, int examId) throws SQLException {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM exams WHERE id = ? AND teacher_id = ?")) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }
}
