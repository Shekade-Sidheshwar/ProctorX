package com.proctorx.servlet;

import com.proctorx.dao.TeacherDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class TeacherDashboardServlet extends TeacherServletSupport {
    private final TeacherDAO teacherDAO = new TeacherDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }
        try {
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("dashboard", teacherDAO.dashboard(teacherId)));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
