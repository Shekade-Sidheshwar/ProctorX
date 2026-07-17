package com.proctorx.servlet;

import com.proctorx.dao.StudentDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class StudentExamServlet extends StudentServletSupport {
    // Main router for student APIs. It delegates smaller actions to focused
    // servlets and keeps all student exam URLs under one controller.
    private final StudentDAO studentDAO = new StudentDAO();
    private final AnswerServlet answerServlet = new AnswerServlet();
    private final ResultServlet resultServlet = new ResultServlet();
    private final ProctoringServlet proctoringServlet = new ProctoringServlet();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // GET endpoints load student-facing data: available exams, attempts,
        // results, and certificates.
        Integer studentId = studentId(request);
        if (studentId == null) {
            notFound(response);
            return;
        }

        String servletPath = request.getServletPath();
        String path = request.getPathInfo();

        try {
            if ("/api/student/exams".equals(servletPath)) {
                handleExamGet(response, studentId, path);
                return;
            }
            if ("/api/student/attempts".equals(servletPath)) {
                handleAttemptGet(response, studentId, path);
                return;
            }
            if ("/api/student/certificates".equals(servletPath)) {
                handleCertificateGet(response, studentId, path);
                return;
            }
            notFound(response);
        } catch (SQLException e) {
            serverError(response);
        } catch (IllegalStateException e) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", e.getMessage()));
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // POST endpoints change attempt state: save answer, submit exam, or
        // record a proctoring warning.
        Integer studentId = studentId(request);
        if (studentId == null) {
            notFound(response);
            return;
        }

        String path = request.getPathInfo();
        String[] parts = path == null ? new String[0] : path.split("/");
        if (parts.length != 3) {
            notFound(response);
            return;
        }

        int attemptId = parseId(parts[1]);
        if ("answer".equals(parts[2])) {
            answerServlet.saveAnswer(response, studentId, attemptId, readJson(request));
            return;
        }

        if ("submit".equals(parts[2])) {
            try {
                JSONObject input = readJson(request);
                JSONArray answers = input.optJSONArray("answers");
                JSONObject result = studentDAO.submitAttempt(studentId, attemptId, answers == null ? new JSONArray() : answers);
                if (result == null) {
                    notFound(response);
                    return;
                }
                json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("result", result));
            } catch (SQLException e) {
                serverError(response);
            }
            return;
        }

        if ("proctoring-event".equals(parts[2])) {
            proctoringServlet.recordEvent(response, studentId, attemptId, readJson(request));
            return;
        }

        notFound(response);
    }

    private void handleExamGet(HttpServletResponse response, int studentId, String path) throws IOException, SQLException {
        // /available lists exams; /{examId}/start creates or resumes an attempt.
        if (path == null || "/".equals(path) || "/available".equals(path)) {
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("exams", studentDAO.listAvailableExams(studentId)));
            return;
        }
        String[] parts = path.split("/");
        if (parts.length == 3 && "start".equals(parts[2])) {
            JSONObject payload = studentDAO.startExam(studentId, parseId(parts[1]));
            if (payload == null) {
                notFound(response);
                return;
            }
            json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("attempt", payload));
            return;
        }
        notFound(response);
    }

    private void handleAttemptGet(HttpServletResponse response, int studentId, String path) throws IOException, SQLException {
        // Attempt history is used on the student dashboard; result is used after submission.
        if (path == null || "/".equals(path)) {
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("attempts", studentDAO.listAttempts(studentId)));
            return;
        }
        String[] parts = path.split("/");
        if (parts.length == 3 && "result".equals(parts[2])) {
            resultServlet.getResult(response, studentId, parseId(parts[1]));
            return;
        }
        notFound(response);
    }

    private void handleCertificateGet(HttpServletResponse response, int studentId, String path) throws IOException, SQLException {
        // Certificate data is returned only when certificates are enabled and
        // the student passed the selected attempt.
        if (path == null || "/".equals(path)) {
            notFound(response);
            return;
        }
        int attemptId = parseId(path.replace("/", ""));
        JSONObject certificate = studentDAO.getCertificate(studentId, attemptId);
        if (certificate == null) {
            json(response, HttpServletResponse.SC_NOT_FOUND,
                    new JSONObject()
                            .put("success", false)
                            .put("message", "Certificate will be available once you pass this exam."));
            return;
        }
        json(response, HttpServletResponse.SC_OK,
                new JSONObject().put("success", true).put("certificate", certificate));
    }
}
