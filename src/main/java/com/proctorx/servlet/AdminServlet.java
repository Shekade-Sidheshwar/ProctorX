package com.proctorx.servlet;

import com.proctorx.dao.AdminDAO;
import com.proctorx.dao.CertificateDAO;
import com.proctorx.dao.EmailLogDAO;
import com.proctorx.dao.SubjectDAO;
import com.proctorx.service.SystemSettingsService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;

public class AdminServlet extends TeacherServletSupport {
    private static final Set<String> EDITABLE_SETTINGS = Set.of(
            "camera_enabled",
            "result_email_enabled",
            "certificate_enabled",
            "certificate_email_enabled",
            "result_visible",
            "max_warnings",
            "auto_submit_enabled");

    private final AdminDAO adminDAO = new AdminDAO();
    private final SubjectDAO subjectDAO = new SubjectDAO();
    private final SystemSettingsService settingsService = new SystemSettingsService();
    private final EmailLogDAO emailLogDAO = new EmailLogDAO();
    private final CertificateDAO certificateDAO = new CertificateDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || "/dashboard".equals(path) || "/".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("dashboard", adminDAO.dashboard()));
                return;
            }
            if ("/settings".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("settings", settingsService.listAll()));
                return;
            }
            if ("/email-logs".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("logs", emailLogDAO.listRecent(100)));
                return;
            }
            if ("/certificates".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("certificates", certificateDAO.listRecent(100)));
                return;
            }
            if ("/certificate-verify".equals(path)) {
                int certificateId = parseId(request.getParameter("id"));
                if (certificateId <= 0) {
                    json(response, HttpServletResponse.SC_BAD_REQUEST,
                            new JSONObject().put("success", false).put("message", "Certificate id is required."));
                    return;
                }
                JSONObject certificate = certificateDAO.verify(certificateId);
                json(response, certificate == null ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_OK,
                        certificate == null
                                ? new JSONObject().put("success", false).put("message", "Certificate not found.")
                                : new JSONObject().put("success", true).put("certificate", certificate));
                return;
            }
            if ("/users".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("users", adminDAO.listUsers()));
                return;
            }
            if ("/exams".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("exams", adminDAO.listExams()));
                return;
            }
            if ("/subjects".equals(path)) {
                json(response, HttpServletResponse.SC_OK,
                        new JSONObject().put("success", true).put("subjects", subjectDAO.listSubjects(false)));
                return;
            }
            notFound(response);
        } catch (SQLException e) {
            e.printStackTrace();
            serverError(response);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (!"/email-logs".equals(path)) {
                notFound(response);
                return;
            }
            int id = parseId(request.getParameter("id"));
            if (id > 0) {
                boolean deleted = emailLogDAO.deleteById(id);
                json(response, deleted ? HttpServletResponse.SC_OK : HttpServletResponse.SC_NOT_FOUND,
                        new JSONObject()
                                .put("success", deleted)
                                .put("message", deleted ? "Email log removed." : "Email log not found.")
                                .put("logs", emailLogDAO.listRecent(100)));
                return;
            }
            int deleted = emailLogDAO.deleteAll();
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject()
                            .put("success", true)
                            .put("message", deleted + " email logs removed.")
                            .put("logs", emailLogDAO.listRecent(100)));
        } catch (SQLException e) {
            e.printStackTrace();
            serverError(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            JSONObject input = readJson(request);
            if ("/subjects".equals(path)) {
                handleSubjectAction(response, input);
                return;
            }
            if (!"/settings".equals(path)) {
                notFound(response);
                return;
            }
            JSONArray settings = input.optJSONArray("settings");
            if (settings == null) {
                json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Settings are required."));
                return;
            }
            for (int i = 0; i < settings.length(); i++) {
                JSONObject setting = settings.getJSONObject(i);
                String key = setting.optString("key", "");
                if (EDITABLE_SETTINGS.contains(key)) {
                    settingsService.set(key, setting.optString("value", ""));
                }
            }
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("settings", settingsService.listAll()));
        } catch (IllegalArgumentException e) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", e.getMessage()));
        } catch (SQLException e) {
            e.printStackTrace();
            serverError(response);
        }
    }

    private void handleSubjectAction(HttpServletResponse response, JSONObject input) throws IOException, SQLException {
        String action = input.optString("action", "add").trim();
        if ("add".equals(action)) {
            int id = subjectDAO.addSubject(input.optString("subjectName", ""));
            json(response, HttpServletResponse.SC_CREATED,
                    new JSONObject()
                            .put("success", true)
                            .put("message", "Subject added.")
                            .put("subjectId", id)
                            .put("subjects", subjectDAO.listSubjects(false)));
            return;
        }
        int id = input.optInt("id", -1);
        if (id <= 0) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new JSONObject().put("success", false).put("message", "Subject id is required."));
            return;
        }
        if ("update".equals(action)) {
            boolean updated = subjectDAO.updateSubject(
                    id,
                    input.optString("subjectName", ""),
                    input.optString("status", "ACTIVE"));
            json(response, updated ? HttpServletResponse.SC_OK : HttpServletResponse.SC_NOT_FOUND,
                    new JSONObject()
                            .put("success", updated)
                            .put("message", updated ? "Subject updated." : "Subject not found.")
                            .put("subjects", subjectDAO.listSubjects(false)));
            return;
        }
        if ("deactivate".equals(action)) {
            boolean deactivated = subjectDAO.deactivateSubject(id);
            json(response, deactivated ? HttpServletResponse.SC_OK : HttpServletResponse.SC_NOT_FOUND,
                    new JSONObject()
                            .put("success", deactivated)
                            .put("message", deactivated ? "Subject deactivated." : "Subject not found.")
                            .put("subjects", subjectDAO.listSubjects(false)));
            return;
        }
        json(response, HttpServletResponse.SC_BAD_REQUEST,
                new JSONObject().put("success", false).put("message", "Unsupported subject action."));
    }
}
