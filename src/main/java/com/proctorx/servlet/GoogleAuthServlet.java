package com.proctorx.servlet;

import com.proctorx.model.User;
import com.proctorx.service.AuthService;
import com.proctorx.service.GoogleTokenVerifier;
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

public class GoogleAuthServlet extends HttpServlet {
    private final AuthService authService = new AuthService();
    private final GoogleTokenVerifier googleTokenVerifier = new GoogleTokenVerifier();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        JSONObject result = new JSONObject();
        try {
            JSONObject json = new JSONObject(readBody(request));
            String credential = json.optString("credential", null);
            String mode = json.optString("mode", "login").trim().toLowerCase();
            String role = json.optString("role", "STUDENT");

            GoogleTokenVerifier.GoogleProfile profile = googleTokenVerifier.verify(credential);
            User user = "signup".equals(mode)
                    ? authService.googleRegister(profile.name(), profile.email(), role)
                    : authService.googleLogin(profile.email());

            if (user == null) {
                result.put("success", false);
                result.put("message", "No ProctorX account is linked with this Google email. Please sign up first.");
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            } else if (!user.isActive()) {
                result.put("success", true);
                result.put("message", "Teacher registration submitted. An admin must approve your account before you can sign in.");
            } else {
                startSession(request, user);
                result.put("success", true);
                result.put("role", normalizeRole(user.getRole()));
                result.put("name", user.getName());
            }
        } catch (IllegalArgumentException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        } catch (IllegalStateException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        } catch (SQLException e) {
            result.put("success", false);
            result.put("message", "Google authentication failed due to server error.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        } catch (IOException e) {
            result.put("success", false);
            result.put("message", "Unable to contact Google authentication service.");
            response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            result.put("success", false);
            result.put("message", "Google authentication was interrupted.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        try (PrintWriter out = response.getWriter()) {
            out.print(result.toString());
        }
    }

    private void startSession(HttpServletRequest request, User user) {
        String role = normalizeRole(user.getRole());
        HttpSession session = request.getSession(true);
        session.setAttribute("userId", user.getId());
        session.setAttribute("role", role);
        session.setAttribute("name", user.getName());
    }

    private String normalizeRole(String role) {
        return role == null ? "" : role.trim().toUpperCase();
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
