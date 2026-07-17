package com.proctorx.servlet;

import com.proctorx.model.User;
import com.proctorx.service.AuthService;
import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;

public class RegisterServlet extends HttpServlet {
    private final AuthService authService = new AuthService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        String body = readBody(request);
        JSONObject json = new JSONObject(body);
        String name = json.optString("name", null);
        String email = json.optString("email", null);
        String password = json.optString("password", null);
        String role = json.optString("role", null);

        JSONObject result = new JSONObject();
        try {
            User user = authService.register(name, email, password, role);
            result.put("success", true);
            result.put("message", "TEACHER".equals(user.getRole())
                    ? "Teacher registration submitted. An admin must approve your account before you can sign in."
                    : "Registration successful.");
            result.put("userId", user.getId());
        } catch (IllegalArgumentException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (SQLException e) {
            result.put("success", false);
            result.put("message", "Unable to register user.");
        }

        try (PrintWriter out = response.getWriter()) {
            out.print(result.toString());
        }
    }

    private String readBody(HttpServletRequest request) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
