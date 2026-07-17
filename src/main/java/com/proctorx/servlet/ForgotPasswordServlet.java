package com.proctorx.servlet;

import com.proctorx.dao.PasswordResetDAO;
import com.proctorx.dao.PasswordResetDAO.PasswordResetToken;
import com.proctorx.dao.UserDAO;
import com.proctorx.model.User;
import com.proctorx.util.EmailUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class ForgotPasswordServlet extends TeacherServletSupport {
    private final UserDAO userDAO = new UserDAO();
    private final PasswordResetDAO passwordResetDAO = new PasswordResetDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        json(response, HttpServletResponse.SC_OK,
                new JSONObject().put("success", true).put("message", "Submit your email to receive a reset link."));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            JSONObject input = readJson(request);
            String email = input.optString("email", "").trim();
            User user = email.isEmpty() ? null : userDAO.findByEmail(email);
            if (user != null && user.isActive()) {
                PasswordResetToken resetToken = passwordResetDAO.createToken(user.getId());
                String baseUrl = request.getScheme() + "://" + request.getServerName()
                        + (request.getServerPort() == 80 || request.getServerPort() == 443 ? "" : ":" + request.getServerPort());
                String resetLink = baseUrl + "/reset-password?token=" + resetToken.token();
                String body = """
                        <div style="font-family:Arial,sans-serif;color:#0f172a;line-height:1.5">
                          <h2>Reset your ProctorX password</h2>
                          <p>Hello %s,</p>
                          <p>Use this link to reset your password. It expires in 1 hour:</p>
                          <p><a href="%s">%s</a></p>
                          <p>Your Gmail OTP verification code is:</p>
                          <p style="font-size:24px;font-weight:bold;letter-spacing:4px">%s</p>
                        </div>
                        """.formatted(escape(user.getName()), resetLink, resetLink, resetToken.otpCode());
                try {
                    EmailUtil.sendEmail(user.getEmail(), "Reset your ProctorX password", body);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("message", "If that email exists, a reset link has been sent."));
        } catch (SQLException e) {
            serverError(response);
        }
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
