package com.proctorx.servlet;

import com.proctorx.dao.TeacherDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class QuestionServlet extends TeacherServletSupport {
    private final TeacherDAO teacherDAO = new TeacherDAO();

    public void addQuestion(HttpServletRequest request, HttpServletResponse response, int teacherId, int examId)
            throws IOException {
        try {
            int questionId = teacherDAO.addQuestion(teacherId, examId, readJson(request));
            if (questionId < 0) {
                notFound(response);
                return;
            }
            json(response, HttpServletResponse.SC_CREATED,
                    new JSONObject().put("success", true).put("questionId", questionId));
        } catch (SQLException e) {
            serverError(response);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        String[] parts = request.getPathInfo() == null ? new String[0] : request.getPathInfo().split("/");
        if (teacherId == null || parts.length != 2) {
            notFound(response);
            return;
        }
        int questionId = parseId(parts[1]);
        try {
            if (teacherDAO.updateQuestion(teacherId, questionId, readJson(request))) {
                json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true));
            } else {
                notFound(response);
            }
        } catch (SQLException e) {
            serverError(response);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        String[] parts = request.getPathInfo() == null ? new String[0] : request.getPathInfo().split("/");
        if (teacherId == null || parts.length != 2) {
            notFound(response);
            return;
        }
        int questionId = parseId(parts[1]);
        try {
            if (teacherDAO.deleteQuestion(teacherId, questionId)) {
                json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true));
            } else {
                notFound(response);
            }
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
