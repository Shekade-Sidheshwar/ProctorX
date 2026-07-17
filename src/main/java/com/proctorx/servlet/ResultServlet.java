package com.proctorx.servlet;

import com.proctorx.dao.StudentDAO;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ResultServlet extends StudentServletSupport {
    private final StudentDAO studentDAO = new StudentDAO();

    public void getResult(HttpServletResponse response, int studentId, int attemptId) throws IOException {
        // Returns score and answer review after submission. Admin settings can
        // temporarily hide results from students.
        try {
            JSONObject result = studentDAO.getResult(studentId, attemptId);
            if (result == null) {
                notFound(response);
                return;
            }
            if (!result.optBoolean("visible", true)) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                        new JSONObject().put("success", false).put("message", "Results are not visible yet."));
                return;
            }
            json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true).put("result", result));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
