package com.proctorx.dao;

import com.proctorx.util.DBUtil;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ExamAnalyticsDAO {
    private final SubjectDAO subjectDAO = new SubjectDAO();

    public JSONObject getAnalytics(int teacherId, int examId) throws SQLException {
        subjectDAO.ensureSubjectSchema();
        try (Connection conn = DBUtil.getConnection()) {
            JSONObject exam = getExam(conn, teacherId, examId);
            if (exam == null) {
                return null;
            }

            int totalMarks = exam.getInt("totalMarks");
            JSONObject summary = getSummary(conn, examId);
            JSONArray distribution = getScoreDistribution(conn, examId, totalMarks);
            JSONArray topStudents = getTopStudents(conn, examId);
            JSONObject warningStats = getWarningStats(conn, examId);
            JSONArray suspiciousAttempts = getSuspiciousAttempts(conn, examId);

            return new JSONObject()
                    .put("exam", exam)
                    .put("totalAttempts", summary.getInt("totalAttempts"))
                    .put("passCount", summary.getInt("passCount"))
                    .put("failCount", summary.getInt("failCount"))
                    .put("passRate", summary.getDouble("passRate"))
                    .put("averageScore", summary.getDouble("averageScore"))
                    .put("highestScore", summary.getDouble("highestScore"))
                    .put("lowestScore", summary.getDouble("lowestScore"))
                    .put("scoreDistribution", distribution)
                    .put("topStudents", topStudents)
                    .put("warningStats", warningStats)
                    .put("suspiciousAttempts", suspiciousAttempts);
        }
    }

    private JSONObject getExam(Connection conn, int teacherId, int examId) throws SQLException {
        String sql = """
                SELECT e.id, e.title, e.subject_id, e.custom_subject_name, s.subject_name, e.total_marks, e.pass_marks
                FROM exams e
                LEFT JOIN subjects s ON s.id = e.subject_id
                WHERE e.id = ? AND e.teacher_id = ?
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            stmt.setInt(2, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new JSONObject()
                        .put("id", rs.getInt("id"))
                        .put("title", rs.getString("title"))
                        .put("subjectName", rs.getString("subject_name") != null
                                ? rs.getString("subject_name")
                                : rs.getString("custom_subject_name") == null ? JSONObject.NULL : rs.getString("custom_subject_name"))
                        .put("totalMarks", rs.getInt("total_marks"))
                        .put("passMarks", rs.getInt("pass_marks"));
            }
        }
    }

    private JSONObject getSummary(Connection conn, int examId) throws SQLException {
        String sql = """
                SELECT COUNT(*) AS total_attempts,
                       COALESCE(SUM(CASE WHEN ea.score >= e.pass_marks THEN 1 ELSE 0 END), 0) AS pass_count,
                       COALESCE(SUM(CASE WHEN ea.score < e.pass_marks THEN 1 ELSE 0 END), 0) AS fail_count,
                       COALESCE(AVG(ea.score), 0) AS average_score,
                       COALESCE(MAX(ea.score), 0) AS highest_score,
                       COALESCE(MIN(ea.score), 0) AS lowest_score
                FROM exam_attempts ea
                JOIN exams e ON e.id = ea.exam_id
                WHERE ea.exam_id = ? AND ea.status <> 'IN_PROGRESS'
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                int totalAttempts = rs.getInt("total_attempts");
                int passCount = rs.getInt("pass_count");
                int failCount = rs.getInt("fail_count");
                double passRate = totalAttempts == 0 ? 0 : passCount * 100.0 / totalAttempts;
                return new JSONObject()
                        .put("totalAttempts", totalAttempts)
                        .put("passCount", passCount)
                        .put("failCount", failCount)
                        .put("passRate", passRate)
                        .put("averageScore", rs.getDouble("average_score"))
                        .put("highestScore", rs.getDouble("highest_score"))
                        .put("lowestScore", rs.getDouble("lowest_score"));
            }
        }
    }

    private JSONArray getScoreDistribution(Connection conn, int examId, int totalMarks) throws SQLException {
        int bucketCount = Math.max(1, (int) Math.ceil(Math.max(totalMarks, 1) / 10.0));
        int[] counts = new int[bucketCount];
        String sql = "SELECT score FROM exam_attempts WHERE exam_id = ? AND status <> 'IN_PROGRESS'";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    double score = Math.max(0, rs.getDouble("score"));
                    int index = Math.min((int) Math.floor(score / 10.0), bucketCount - 1);
                    counts[index]++;
                }
            }
        }

        JSONArray buckets = new JSONArray();
        for (int i = 0; i < bucketCount; i++) {
            int start = i == 0 ? 0 : i * 10 + 1;
            int end = Math.min((i + 1) * 10, totalMarks);
            buckets.put(new JSONObject()
                    .put("label", start + "-" + end)
                    .put("count", counts[i]));
        }
        return buckets;
    }

    private JSONArray getTopStudents(Connection conn, int examId) throws SQLException {
        String sql = """
                SELECT u.name, u.email, ea.score,
                       CASE WHEN ea.score >= e.pass_marks THEN 'Pass' ELSE 'Fail' END AS pass_fail
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                JOIN exams e ON e.id = ea.exam_id
                WHERE ea.exam_id = ? AND ea.status <> 'IN_PROGRESS'
                ORDER BY ea.score DESC, ea.end_time ASC
                LIMIT 5
                """;
        JSONArray students = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    students.put(new JSONObject()
                            .put("name", rs.getString("name"))
                            .put("email", rs.getString("email"))
                            .put("score", rs.getDouble("score"))
                            .put("passFail", rs.getString("pass_fail")));
                }
            }
        }
        return students;
    }

    private JSONObject getWarningStats(Connection conn, int examId) throws SQLException {
        int zero = 0;
        int one = 0;
        int two = 0;
        int threePlus = 0;
        String sql = """
                SELECT ea.id, COALESCE(MAX(pl.warning_count), 0) AS warnings
                FROM exam_attempts ea
                LEFT JOIN proctoring_logs pl ON pl.attempt_id = ea.id
                WHERE ea.exam_id = ? AND ea.status <> 'IN_PROGRESS'
                GROUP BY ea.id
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int warnings = rs.getInt("warnings");
                    if (warnings <= 0) {
                        zero++;
                    } else if (warnings == 1) {
                        one++;
                    } else if (warnings == 2) {
                        two++;
                    } else {
                        threePlus++;
                    }
                }
            }
        }
        return new JSONObject()
                .put("zero", zero)
                .put("one", one)
                .put("two", two)
                .put("threePlus", threePlus);
    }

    private JSONArray getSuspiciousAttempts(Connection conn, int examId) throws SQLException {
        String sql = """
                SELECT ea.id AS attempt_id, u.name, u.email,
                       COALESCE(MAX(pl.warning_count), 0) AS warning_count
                FROM exam_attempts ea
                JOIN users u ON u.id = ea.student_id
                LEFT JOIN proctoring_logs pl ON pl.attempt_id = ea.id
                WHERE ea.exam_id = ? AND ea.status <> 'IN_PROGRESS'
                GROUP BY ea.id, u.name, u.email
                HAVING warning_count >= 2
                ORDER BY warning_count DESC, u.name
                """;
        JSONArray attempts = new JSONArray();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    attempts.put(new JSONObject()
                            .put("attemptId", rs.getInt("attempt_id"))
                            .put("name", rs.getString("name"))
                            .put("email", rs.getString("email"))
                            .put("warningCount", rs.getInt("warning_count")));
                }
            }
        }
        return attempts;
    }
}
