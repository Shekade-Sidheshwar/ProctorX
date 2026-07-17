package com.proctorx.servlet;

import com.proctorx.dao.StudentDAO;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class AnswerServlet extends StudentServletSupport {
    private final StudentDAO studentDAO = new StudentDAO();

    public void saveAnswer(HttpServletResponse response, int studentId, int attemptId, JSONObject input) throws IOException {
        // Saves one answer for an in-progress attempt. The DAO verifies that
        // the attempt belongs to this student and that the question is valid.
        try {
            boolean saved = studentDAO.saveAnswer(
                    studentId,
                    attemptId,
                    input.getInt("questionId"),
                    input.optString("selectedOption", null));
            if (!saved) {
                notFound(response);
                return;
            }
            json(response, HttpServletResponse.SC_OK, new JSONObject().put("success", true));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
