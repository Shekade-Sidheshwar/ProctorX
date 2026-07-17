package com.proctorx.servlet;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;

abstract class StudentServletSupport extends TeacherServletSupport {
    protected Integer studentId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            return null;
        }
        return (Integer) session.getAttribute("userId");
    }
}
