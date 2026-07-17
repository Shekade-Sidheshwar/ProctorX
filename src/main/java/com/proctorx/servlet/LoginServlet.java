package com.proctorx.servlet;

import com.proctorx.model.User;
import com.proctorx.service.AuthService;
import org.json.JSONObject;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;

public class LoginServlet extends HttpServlet {
    private final AuthService authService = new AuthService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        String body = readBody(request);
        JSONObject json = new JSONObject(body);
        String email = json.optString("email", null);
        String password = json.optString("password", null);

        JSONObject result = new JSONObject();
        try {
            User user = authService.login(email, password);
            if (user != null) {
                String role = user.getRole() == null ? "" : user.getRole().trim().toUpperCase();
                HttpSession session = request.getSession(true);
                session.setAttribute("userId", user.getId());
                session.setAttribute("role", role);
                session.setAttribute("name", user.getName());
                result.put("success", true);
                result.put("role", role);
                result.put("name", user.getName());
            } else {
                result.put("success", false);
                result.put("message", "Invalid email or password.");
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            }
        } catch (SQLException e) {
            result.put("success", false);
            result.put("message", "Login failed due to server error.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        } catch (IllegalStateException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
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
