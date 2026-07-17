package com.proctorx.servlet;

import com.proctorx.dao.SubjectDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class SubjectServlet extends TeacherServletSupport {
    private final SubjectDAO subjectDAO = new SubjectDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("subjects", subjectDAO.listSubjects(true)));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
