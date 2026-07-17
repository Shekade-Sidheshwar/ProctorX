package com.proctorx.model;

public class ResultExportRow {
    private final String examTitle;
    private final String studentName;
    private final String email;
    private final double score;
    private final int totalMarks;
    private final String passFail;
    private final String evaluatedAt;

    public ResultExportRow(String examTitle, String studentName, String email, double score, int totalMarks, String passFail, String evaluatedAt) {
        this.examTitle = examTitle;
        this.studentName = studentName;
        this.email = email;
        this.score = score;
        this.totalMarks = totalMarks;
        this.passFail = passFail;
        this.evaluatedAt = evaluatedAt;
    }

    public String getExamTitle() {
        return examTitle;
    }

    public String getStudentName() {
        return studentName;
    }

    public String getEmail() {
        return email;
    }

    public double getScore() {
        return score;
    }

    public int getTotalMarks() {
        return totalMarks;
    }

    public String getPassFail() {
        return passFail;
    }

    public String getEvaluatedAt() {
        return evaluatedAt;
    }
}
