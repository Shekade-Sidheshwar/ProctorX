package com.proctorx.servlet;

import com.proctorx.dao.TeacherDAO;
import com.proctorx.dao.ReattemptGrantDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ExamServlet extends TeacherServletSupport {
    private final TeacherDAO teacherDAO = new TeacherDAO();
    private final ReattemptGrantDAO reattemptGrantDAO = new ReattemptGrantDAO();
    private final QuestionServlet questionServlet = new QuestionServlet();
    private final ResultsServlet resultsServlet = new ResultsServlet();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("exams", teacherDAO.listExams(teacherId)));
                return;
            }

            String[] parts = path.split("/");
            int examId = parts.length > 1 ? parseId(parts[1]) : -1;
            if (examId < 1) {
                notFound(response);
                return;
            }

            if (parts.length == 2) {
                JSONObject exam = teacherDAO.getExamDetail(teacherId, examId);
                if (exam == null) {
                    notFound(response);
                } else {
                    json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("exam", exam));
                }
                return;
            }

            if (parts.length == 3 && "results".equals(parts[2])) {
                resultsServlet.listResults(response, teacherId, examId);
                return;
            }

            if (parts.length == 3 && "missed-students".equals(parts[2])) {
                JSONArrayPayload(response, reattemptGrantDAO.listMissedStudents(teacherId, role(request), examId), "students");
                return;
            }

            if (parts.length == 3 && "reattempt-grants".equals(parts[2])) {
                JSONArrayPayload(response, reattemptGrantDAO.listGrants(teacherId, role(request), examId), "grants");
                return;
            }

            if (parts.length == 4 && "results".equals(parts[2])) {
                resultsServlet.resultDetail(response, teacherId, examId, parseId(parts[3]));
                return;
            }

            notFound(response);
        } catch (SQLException e) {
            serverError(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }

        String path = request.getPathInfo();
        if (path == null || "/".equals(path)) {
            try {
                int examId = teacherDAO.createExam(teacherId, readJson(request));
                json(response, HttpServletResponse.SC_CREATED,
                        new JSONObject().put("success", true).put("examId", examId));
            } catch (IllegalArgumentException e) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", e.getMessage()));
            } catch (SQLException e) {
                serverError(response);
            }
            return;
        }

        String[] parts = path.split("/");
        if (parts.length == 3 && "questions".equals(parts[2])) {
            questionServlet.addQuestion(request, response, teacherId, parseId(parts[1]));
            return;
        }

        if (parts.length == 3 && "reattempt-grant".equals(parts[2])) {
            try {
                JSONObject grant = reattemptGrantDAO.createGrant(teacherId, role(request), parseId(parts[1]), readJson(request));
                if (grant == null) {
                    notFound(response);
                    return;
                }
                json(response, HttpServletResponse.SC_CREATED,
                        new JSONObject().put("success", true).put("grant", grant));
            } catch (IllegalArgumentException e) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", e.getMessage()));
            } catch (SQLException e) {
                serverError(response);
            }
            return;
        }

        notFound(response);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        String[] parts = request.getPathInfo() == null ? new String[0] : request.getPathInfo().split("/");
        if (teacherId == null || parts.length != 2 || !"/api/teacher/reattempt-grants".equals(request.getServletPath())) {
            notFound(response);
            return;
        }
        try {
            if (reattemptGrantDAO.revokeGrant(teacherId, role(request), Long.parseLong(parts[1]))) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("message", "Re-attempt grant revoked."));
            } else {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Only active re-attempt grants can be revoked."));
            }
        } catch (NumberFormatException e) {
            notFound(response);
        } catch (SQLException e) {
            serverError(response);
        }
    }

    private void JSONArrayPayload(HttpServletResponse response, Object data, String key) throws IOException {
        if (data == null) {
            notFound(response);
            return;
        }
        json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put(key, data));
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        String[] parts = request.getPathInfo() == null ? new String[0] : request.getPathInfo().split("/");
        if (teacherId == null || parts.length < 2) {
            notFound(response);
            return;
        }
        try {
            if (parts.length == 2) {
                if (teacherDAO.updateExamMarks(teacherId, parseId(parts[1]), readJson(request))) {
                    json(response, HttpServletResponse.SC_OK,
                            new JSONObject().put("success", true).put("message", "Exam marks updated."));
                } else {
                    notFound(response);
                }
                return;
            }
            if (parts.length != 3 || !"publish".equals(parts[2])) {
                notFound(response);
                return;
            }
            if (teacherDAO.publishExam(teacherId, parseId(parts[1]))) {
                json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true));
            } else {
                notFound(response);
            }
        } catch (IllegalArgumentException e) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", e.getMessage()));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
