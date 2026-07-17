package com.proctorx.servlet;

import com.proctorx.dao.AuditLogDAO;
import com.proctorx.dao.UserDAO;
import com.proctorx.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.json.JSONObject;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.sql.SQLException;

public class ChangePasswordServlet extends TeacherServletSupport {
    private final UserDAO userDAO = new UserDAO();
    private final AuditLogDAO auditLogDAO = new AuditLogDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            json(response, HttpServletResponse.SC_UNAUTHORIZED,
                    new JSONObject().put("success", false).put("message", "Authentication required."));
            return;
        }

        int userId = (Integer) session.getAttribute("userId");
        try {
            JSONObject input = readJson(request);
            String currentPassword = input.optString("currentPassword", "");
            String newPassword = input.optString("newPassword", "");
            String confirmPassword = input.optString("confirmPassword", "");

            User user = userDAO.findById(userId);
            if (user == null || !BCrypt.checkpw(currentPassword, user.getPasswordHash())) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Current password is incorrect."));
                return;
            }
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

            userDAO.updatePassword(userId, BCrypt.hashpw(newPassword, BCrypt.gensalt()));
            auditLogDAO.log(userId, "CHANGE_PASSWORD", "User changed password.");
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("message", "Password changed successfully."));
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
