package com.proctorx.servlet;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import com.proctorx.dao.ResultDAO;
import com.proctorx.dao.UserDAO;
import com.proctorx.model.ResultExportRow;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

public class ExportResultsServlet extends TeacherServletSupport {
    private final ResultDAO resultDAO = new ResultDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            json(response, HttpServletResponse.SC_UNAUTHORIZED,
                    new org.json.JSONObject().put("success", false).put("message", "Authentication required."));
            return;
        }

        int userId = (Integer) session.getAttribute("userId");
        String role = session.getAttribute("role") == null ? "" : session.getAttribute("role").toString().trim().toUpperCase();
        int examId = parseId(request.getParameter("examId"));
        String format = request.getParameter("format") == null ? "csv" : request.getParameter("format").trim().toLowerCase();
        if (examId <= 0 || (!"csv".equals(format) && !"pdf".equals(format))) {
            json(response, HttpServletResponse.SC_BAD_REQUEST,
                    new org.json.JSONObject().put("success", false).put("message", "Valid examId and format are required."));
            return;
        }

        try {
            if (!userDAO.isActive(userId)) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                        new org.json.JSONObject().put("success", false).put("message", "Your account has been deactivated."));
                return;
            }
            if (!"ADMIN".equals(role) && (!"TEACHER".equals(role) || !resultDAO.teacherOwnsExam(userId, examId))) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                        new org.json.JSONObject().put("success", false).put("message", "You cannot export these results."));
                return;
            }

            List<ResultExportRow> results = resultDAO.getResultsByExam(examId);
            if ("pdf".equals(format)) {
                writePdf(response, examId, results);
            } else {
                writeCsv(response, examId, results);
            }
        } catch (SQLException e) {
            serverError(response);
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("text/plain");
            response.getWriter().print("Unable to export results.");
        }
    }

    private void writeCsv(HttpServletResponse response, int examId, List<ResultExportRow> results) throws IOException {
        response.setContentType("text/csv");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"results_examId_" + examId + ".csv\"");
        try (PrintWriter writer = response.getWriter()) {
            writer.println("Student Name,Email,Score,Total Marks,Pass/Fail,Date");
            for (ResultExportRow row : results) {
                writer.printf("%s,%s,%.2f,%d,%s,%s%n",
                        csv(row.getStudentName()),
                        csv(row.getEmail()),
                        row.getScore(),
                        row.getTotalMarks(),
                        csv(row.getPassFail()),
                        csv(row.getEvaluatedAt()));
            }
        }
    }

    private void writePdf(HttpServletResponse response, int examId, List<ResultExportRow> results) throws Exception {
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"results_examId_" + examId + ".pdf\"");

        String examTitle = results.isEmpty() ? "Exam " + examId : results.get(0).getExamTitle();
        long passCount = results.stream().filter(row -> "Pass".equalsIgnoreCase(row.getPassFail())).count();
        double passRate = results.isEmpty() ? 0 : (passCount * 100.0 / results.size());

        Document document = new Document();
        PdfWriter.getInstance(document, response.getOutputStream());
        document.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 10, BaseColor.DARK_GRAY);
        Paragraph title = new Paragraph("Exam Results - " + examTitle, titleFont);
        title.setSpacingAfter(8);
        document.add(title);

        Paragraph subtitle = new Paragraph(
                "Generated: " + LocalDateTime.now() + " | Total students: " + results.size() + " | Pass rate: " + String.format("%.1f%%", passRate),
                subtitleFont);
        subtitle.setSpacingAfter(14);
        document.add(subtitle);

        PdfPTable table = new PdfPTable(new float[]{2.0f, 2.4f, 1.0f, 1.0f, 1.1f, 1.6f});
        table.setWidthPercentage(100);
        addHeader(table, "Name");
        addHeader(table, "Email");
        addHeader(table, "Score");
        addHeader(table, "Total");
        addHeader(table, "Pass/Fail");
        addHeader(table, "Date");

        for (int i = 0; i < results.size(); i++) {
            ResultExportRow row = results.get(i);
            BaseColor shade = i % 2 == 0 ? BaseColor.WHITE : new BaseColor(245, 245, 245);
            addCell(table, row.getStudentName(), shade);
            addCell(table, row.getEmail(), shade);
            addCell(table, String.format("%.2f", row.getScore()), shade);
            addCell(table, Integer.toString(row.getTotalMarks()), shade);
            addCell(table, row.getPassFail(), "Pass".equalsIgnoreCase(row.getPassFail()) ? new BaseColor(209, 250, 229) : new BaseColor(254, 226, 226));
            addCell(table, row.getEvaluatedAt(), shade);
        }

        document.add(table);
        document.close();
    }

    private void addHeader(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, BaseColor.WHITE)));
        cell.setBackgroundColor(new BaseColor(51, 65, 85));
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setPadding(6);
        table.addCell(cell);
    }

    private void addCell(PdfPTable table, String text, BaseColor background) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, FontFactory.getFont(FontFactory.HELVETICA, 8)));
        cell.setBackgroundColor(background);
        cell.setPadding(5);
        table.addCell(cell);
    }

    private String csv(String value) {
        String safe = value == null ? "" : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
