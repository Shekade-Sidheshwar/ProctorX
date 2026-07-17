package com.proctorx.servlet;

import com.proctorx.dao.ExamAnalyticsDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ExamAnalyticsServlet extends TeacherServletSupport {
    private final ExamAnalyticsDAO analyticsDAO = new ExamAnalyticsDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }

        int examId = parseId(request.getParameter("examId"));
        if (examId <= 0) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", "Valid examId is required."));
            return;
        }

        try {
            JSONObject analytics = analyticsDAO.getAnalytics(teacherId, examId);
            if (analytics == null) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                        new JSONObject().put("success", false).put("message", "You cannot view analytics for this exam."));
                return;
            }
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("analytics", analytics));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
