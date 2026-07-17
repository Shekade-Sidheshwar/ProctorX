package com.proctorx.servlet;

import com.proctorx.service.ProctoringService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ProctoringServlet extends StudentServletSupport {
    private final ProctoringService proctoringService = new ProctoringService();

    public void recordEvent(HttpServletResponse response, int studentId, int attemptId, JSONObject input) throws IOException {
        // Records suspicious activity during an exam and lets the service decide
        // whether the attempt should continue or be auto-submitted.
        try {
            JSONObject result = proctoringService.recordEvent(
                    studentId,
                    attemptId,
                    input.optString("eventType", "UNKNOWN"),
                    input.optInt("warningCount", 0),
                    input.optString("detail", null));
            if (result == null) {
                notFound(response);
                return;
            }
            json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("result", result));
        } catch (SQLException e) {
            serverError(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer studentId = studentId(request);
        String[] parts = request.getPathInfo() == null ? new String[0] : request.getPathInfo().split("/");
        if (studentId == null || parts.length != 3 || !"proctoring-event".equals(parts[2])) {
            notFound(response);
            return;
        }

        recordEvent(response, studentId, parseId(parts[1]), readJson(request));
    }
}
