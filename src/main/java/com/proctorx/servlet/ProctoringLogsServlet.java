package com.proctorx.servlet;

import com.proctorx.dao.ProctoringLogDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ProctoringLogsServlet extends TeacherServletSupport {
    private final ProctoringLogDAO proctoringLogDAO = new ProctoringLogDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }
        int attemptId = parseId(request.getParameter("attemptId"));
        if (attemptId <= 0) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", "Valid attemptId is required."));
            return;
        }
        try {
            JSONObject payload = proctoringLogDAO.getAttemptLogsForTeacher(teacherId, attemptId);
            if (payload == null) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                        new JSONObject().put("success", false).put("message", "You cannot view logs for this attempt."));
                return;
            }
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("proctoring", payload));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
