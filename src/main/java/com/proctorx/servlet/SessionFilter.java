package com.proctorx.servlet;

import com.proctorx.dao.UserDAO;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

public class SessionFilter extends HttpFilter implements Filter {
    private final UserDAO userDAO = new UserDAO();

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // no initialization required
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();
        String contextPath = httpRequest.getContextPath();
        boolean adminPath = path.startsWith(contextPath + "/api/admin")
                || path.equals(contextPath + "/admin/test-email");
        boolean teacherPath = path.startsWith(contextPath + "/api/teacher");
        boolean studentPath = path.startsWith(contextPath + "/api/student")
                || path.startsWith(contextPath + "/student/certificate");
        boolean profilePath = path.startsWith(contextPath + "/api/profile")
                || path.startsWith(contextPath + "/profile/change-password");
        if (adminPath || teacherPath || studentPath || profilePath) {
            HttpSession session = httpRequest.getSession(false);
            if (session == null || session.getAttribute("userId") == null) {
                httpResponse.setContentType("application/json");
                httpResponse.setCharacterEncoding("UTF-8");
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                httpResponse.getWriter().print("{\"success\":false,\"message\":\"Authentication required.\"}");
                return;
            }
            Integer userId = (Integer) session.getAttribute("userId");
            try {
                if (!userDAO.isActive(userId)) {
                    session.invalidate();
                    httpResponse.setContentType("application/json");
                    httpResponse.setCharacterEncoding("UTF-8");
                    httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    httpResponse.getWriter().print("{\"success\":false,\"message\":\"Your account has been deactivated.\"}");
                    return;
                }
            } catch (SQLException e) {
                httpResponse.setContentType("application/json");
                httpResponse.setCharacterEncoding("UTF-8");
                httpResponse.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                httpResponse.getWriter().print("{\"success\":false,\"message\":\"Server error.\"}");
                return;
            }
            Object roleAttribute = session.getAttribute("role");
            String role = roleAttribute == null ? "" : roleAttribute.toString().trim().toUpperCase();
            session.setAttribute("role", role);
            if (!profilePath && (adminPath && !"ADMIN".equals(role)
                    || teacherPath && !("TEACHER".equals(role) || "ADMIN".equals(role))
                    || studentPath && !"STUDENT".equals(role))) {
                httpResponse.setContentType("application/json");
                httpResponse.setCharacterEncoding("UTF-8");
                httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
                httpResponse.getWriter().print("{\"success\":false,\"message\":\"You do not have access to this area.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // no resource cleanup required
    }
}
