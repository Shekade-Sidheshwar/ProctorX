package com.proctorx.servlet;

import com.proctorx.dao.TeacherDAO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ResultsServlet extends TeacherServletSupport {
    private final TeacherDAO teacherDAO = new TeacherDAO();

    public void listResults(HttpServletResponse response, int teacherId, int examId) throws IOException {
        try {
            JSONArray results = teacherDAO.listResults(teacherId, examId);
            if (results == null) {
                notFound(response);
                return;
            }
            json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("results", results));
        } catch (SQLException e) {
            serverError(response);
        }
    }

    public void resultDetail(HttpServletResponse response, int teacherId, int examId, int attemptId) throws IOException {
        try {
            JSONObject detail = teacherDAO.getResultDetail(teacherId, examId, attemptId);
            if (detail == null) {
                notFound(response);
                return;
            }
            json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("result", detail));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
