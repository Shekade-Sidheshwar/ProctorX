package com.proctorx.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.json.JSONObject;

import java.io.IOException;
import java.io.PrintWriter;

public class MeServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        JSONObject result = new JSONObject();
        if (session == null || session.getAttribute("userId") == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            result.put("success", false).put("message", "Authentication required.");
        } else {
            String role = session.getAttribute("role") == null
                    ? ""
                    : session.getAttribute("role").toString().trim().toUpperCase();
            session.setAttribute("role", role);
            result.put("success", true)
                    .put("userId", session.getAttribute("userId"))
                    .put("name", session.getAttribute("name"))
                    .put("role", role);
        }

        try (PrintWriter out = response.getWriter()) {
            out.print(result.toString());
        }
    }
}
