package com.proctorx.servlet;

import com.proctorx.dao.EmailLogDAO;
import com.proctorx.dao.UserDAO;
import com.proctorx.model.User;
import com.proctorx.util.EmailUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.json.JSONObject;

import java.io.IOException;

public class TestEmailServlet extends TeacherServletSupport {
    private final UserDAO userDAO = new UserDAO();
    private final EmailLogDAO emailLogDAO = new EmailLogDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            json(response, HttpServletResponse.SC_UNAUTHORIZED,
                    new JSONObject().put("success", false).put("message", "Authentication required."));
            return;
        }

        int adminId = (Integer) session.getAttribute("userId");
        String adminEmail = "";
        try {
            User admin = userDAO.findById(adminId);
            if (admin == null || admin.getEmail() == null || admin.getEmail().isBlank()) {
                throw new IllegalStateException("Admin email address was not found.");
            }
            adminEmail = admin.getEmail();
            String htmlBody = """
                    <div style="font-family:Arial,sans-serif;color:#0f172a;line-height:1.5">
                      <h2 style="margin:0 0 12px">SMTP Test</h2>
                      <p>Your ProctorX email settings are working correctly.</p>
                    </div>
                    """;
            EmailUtil.sendEmail(adminEmail, "ProctorX SMTP Test", htmlBody);
            emailLogDAO.log(adminId, "smtp_test", "SENT");
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject()
                            .put("success", true)
                            .put("adminEmail", adminEmail)
                            .put("message", "Test email sent."));
        } catch (Exception e) {
            emailLogDAO.log(adminId, "smtp_test", "FAILED");
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject()
                            .put("success", false)
                            .put("adminEmail", adminEmail)
                            .put("message", e.getMessage() == null ? "Unable to send test email." : e.getMessage()));
        }
    }
}
