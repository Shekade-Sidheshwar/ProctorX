package com.proctorx.servlet;

import com.proctorx.dao.QuestionDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

public class QuestionBankServlet extends TeacherServletSupport {
    private final QuestionDAO questionDAO = new QuestionDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }
        try {
            json(response, HttpServletResponse.SC_OK,
                    new JSONObject().put("success", true).put("questions", questionDAO.getBankQuestions(teacherId)));
        } catch (SQLException e) {
            serverError(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Integer teacherId = teacherId(request);
        if (teacherId == null) {
            notFound(response);
            return;
        }
        try {
            JSONObject input = readJson(request);
            String action = input.optString("action", "").trim();
            switch (action) {
                case "add" -> {
                    int questionId = questionDAO.addToBank(teacherId, input);
                    json(response, HttpServletResponse.SC_CREATED,
                            new JSONObject().put("success", true).put("questionId", questionId));
                }
                case "delete" -> {
                    int questionId = input.optInt("questionId", -1);
                    if (questionDAO.isCopiedToLiveExam(questionId)) {
                        json(response, HttpServletResponse.SC_BAD_REQUEST,
                                new JSONObject().put("success", false).put("message", "This bank question is already copied to a live exam."));
                        return;
                    }
                    if (questionDAO.deleteBankQuestion(teacherId, questionId)) {
                        json(response, HttpServletResponse.SC_OK,
                                new JSONObject().put("success", true).put("message", "Question deleted."));
                    } else {
                        notFound(response);
                    }
                }
                case "import" -> {
                    int questionId = questionDAO.importFromBank(
                            teacherId,
                            input.optInt("bankQuestionId", -1),
                            input.optInt("examId", -1));
                    if (questionId < 1) {
                        notFound(response);
                        return;
                    }
                    json(response, HttpServletResponse.SC_OK,
                            new JSONObject().put("success", true).put("questionId", questionId));
                }
                case "saveToBank" -> {
                    boolean saved = questionDAO.saveToBank(input.optInt("questionId", -1), teacherId);
                    if (saved) {
                        json(response, HttpServletResponse.SC_OK,
                                new JSONObject().put("success", true).put("message", "Question saved to bank."));
                    } else {
                        notFound(response);
                    }
                }
                default -> json(response, HttpServletResponse.SC_BAD_REQUEST,
                        new JSONObject().put("success", false).put("message", "Unsupported question bank action."));
            }
        } catch (SQLException e) {
            serverError(response);
        }
    }
}
