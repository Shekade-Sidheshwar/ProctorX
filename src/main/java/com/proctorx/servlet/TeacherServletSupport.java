package com.proctorx.servlet;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpSession;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;

abstract class TeacherServletSupport extends HttpServlet {
    protected Integer teacherId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            return null;
        }
        return (Integer) session.getAttribute("userId");
    }

    protected String role(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object role = session == null ? null : session.getAttribute("role");
        return role == null ? "" : role.toString().trim().toUpperCase();
    }

    protected JSONObject readJson(HttpServletRequest request) throws IOException {
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }
        return body.isEmpty() ? new JSONObject() : new JSONObject(body.toString());
    }

    protected void json(HttpServletResponse response, int status, JSONObject payload) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        try (PrintWriter out = response.getWriter()) {
            out.print(payload.toString());
        }
    }

    protected void notFound(HttpServletResponse response) throws IOException {
        json(response, HttpServletResponse.SC_NOT_FOUND,
                new JSONObject().put("success", false).put("message", "Resource not found."));
    }

    protected void serverError(HttpServletResponse response) throws IOException {
        json(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                new JSONObject().put("success", false).put("message", "Server error."));
    }

    protected int parseId(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
