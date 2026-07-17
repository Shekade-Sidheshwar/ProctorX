package com.proctorx.servlet;

import com.proctorx.dao.AdminDAO;
import com.proctorx.dao.UserDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class AdminUserServlet extends TeacherServletSupport {
    private final AdminDAO adminDAO = new AdminDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("users", adminDAO.listUsers()));
        } catch (SQLException e) {
            e.printStackTrace();
            serverError(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            JSONObject input = readJson(request);
            int id = input.optInt("id", -1);
            String action = input.optString("action", "").trim();
            if (id <= 0 || action.isEmpty()) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "User id and action are required."));
                return;
            }

            switch (action) {
                case "activate" -> respond(response, userDAO.activateUser(id), "User activated.", "User not found.");
                case "deactivate" -> respond(response, userDAO.deactivateUser(id), "User deactivated.", "User not found.");
                case "changeRole" -> changeRole(response, id, input.optString("newRole", ""));
                case "delete" -> deleteUser(response, id);
                default -> json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Unsupported user action."));
            }
        } catch (IllegalArgumentException e) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", e.getMessage()));
        } catch (SQLException e) {
            e.printStackTrace();
            serverError(response);
        }
    }

    private void changeRole(HttpServletResponse response, int id, String newRole) throws IOException, SQLException {
        boolean changed = userDAO.changeRole(id, newRole);
        respond(response, changed, "User role updated.", "User not found.");
    }

    private void deleteUser(HttpServletResponse response, int id) throws IOException, SQLException {
        boolean deleted = userDAO.deleteUser(id);
        respond(response, deleted, "User deleted.", "User not found or could not be deleted.");
    }

    private void respond(HttpServletResponse response, boolean success, String successMessage, String failureMessage) throws IOException {
        json(response, success ? HttpServletResponse.SC_OK : HttpServletResponse.SC_NOT_FOUND,
                new JSONObject().put("success", success).put("message", success ? successMessage : failureMessage));
    }
}
