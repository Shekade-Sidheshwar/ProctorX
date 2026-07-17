package com.proctorx.servlet;

import com.proctorx.dao.CertificateDAO;
import com.proctorx.dao.CertificateDAO.CertificateRecord;
import com.proctorx.service.CertificateService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

public class DownloadCertificateServlet extends TeacherServletSupport {
    private final CertificateDAO certificateDAO = new CertificateDAO();
    private final CertificateService certificateService = new CertificateService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            json(response, HttpServletResponse.SC_UNAUTHORIZED,
                    new org.json.JSONObject().put("success", false).put("message", "Authentication required."));
            return;
        }

        int studentId = (Integer) session.getAttribute("userId");
        int certificateId = parseId(request.getParameter("id"));
        if (certificateId <= 0) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new org.json.JSONObject().put("success", false).put("message", "Certificate id is required."));
            return;
        }

        try {
            CertificateRecord certificate = certificateDAO.getCertificateById(certificateId);
            if (certificate == null) {
                notFound(response);
                return;
            }
            if (certificate.studentId() != studentId) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                        new org.json.JSONObject().put("success", false).put("message", "You cannot download this certificate."));
                return;
            }

            Path file = Path.of(certificate.filePath());
            if (!Files.exists(file) && certificate.passed()) {
                String regeneratedPath = certificateService.generateForAttempt(studentId, certificate.attemptId());
                if (regeneratedPath != null) {
                    certificateDAO.updateFilePath(certificate.id(), regeneratedPath);
                    file = Path.of(regeneratedPath);
                }
            }
            if (!Files.exists(file)) {
                notFound(response);
                return;
            }

            response.setContentType("application/pdf");
            response.setHeader("Content-Disposition",
                    "attachment; filename=\"certificate_" + safeFilename(certificate.examTitle()) + ".pdf\"");
            response.setContentLengthLong(Files.size(file));
            Files.copy(file, response.getOutputStream());
        } catch (SQLException e) {
            serverError(response);
        }
    }

    private String safeFilename(String value) {
        String safe = value == null ? "exam" : value.replaceAll("[^A-Za-z0-9_-]+", "_");
        return safe.isBlank() ? "exam" : safe;
    }
}
