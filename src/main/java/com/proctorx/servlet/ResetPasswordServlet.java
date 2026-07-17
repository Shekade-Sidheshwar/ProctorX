package com.proctorx.servlet;

import com.proctorx.dao.PasswordResetDAO;
import com.proctorx.dao.PasswordResetDAO.PasswordResetToken;
import com.proctorx.dao.UserDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.sql.SQLException;

public class ResetPasswordServlet extends TeacherServletSupport {
    private final PasswordResetDAO passwordResetDAO = new PasswordResetDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            PasswordResetToken token = passwordResetDAO.getValidToken(request.getParameter("token"));
            if (token == null) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Reset link is invalid or expired."));
                return;
            }
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("message", "Reset token is valid."));
        } catch (SQLException e) {
            serverError(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            JSONObject input = readJson(request);
            String tokenValue = input.optString("token", "");
            String otpCode = input.optString("otpCode", "");
            String newPassword = input.optString("newPassword", "");
            String confirmPassword = input.optString("confirmPassword", "");

            if (!newPassword.equals(confirmPassword)) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Passwords do not match."));
                return;
            }
            if (newPassword.length() < 8) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Password must be at least 8 characters."));
                return;
            }

            PasswordResetToken token = passwordResetDAO.getValidToken(tokenValue, otpCode);
            if (token == null) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Reset link or OTP is invalid or expired."));
                return;
            }

            userDAO.updatePassword(token.userId(), BCrypt.hashpw(newPassword, BCrypt.gensalt()));
            passwordResetDAO.markUsed(token.id());
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("message", "Password reset successful."));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
