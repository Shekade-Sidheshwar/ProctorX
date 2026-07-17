package com.proctorx.service;

import com.proctorx.dao.UserDAO;
import com.proctorx.model.User;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;

public class AuthService {
    private final UserDAO userDAO = new UserDAO();

    public User register(String name, String email, String password, String role) throws SQLException {
        if (name == null || name.isBlank() || email == null || email.isBlank() || password == null || password.isBlank() || role == null || role.isBlank()) {
            throw new IllegalArgumentException("Name, email, password, and role are required.");
        }
        String normalizedRole = normalizeRole(role);
        if ("ADMIN".equals(normalizedRole)) {
            throw new IllegalArgumentException("Admin accounts can only be created by an existing administrator.");
        }
        if (userDAO.findByEmail(email) != null) {
            throw new IllegalArgumentException("A user with this email already exists.");
        }
        String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt());
        User user = new User(name.trim(), email.trim(), passwordHash, normalizedRole);
        if ("TEACHER".equals(normalizedRole)) {
            user.setActive(false);
        }
        userDAO.save(user);
        return user;
    }

    public User login(String email, String password) throws SQLException {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return null;
        }
        User user = userDAO.findByEmail(email);
        if (user == null) {
            return null;
        }
        if (!user.isActive()) {
            String role = normalizeRole(user.getRole());
            throw new IllegalStateException("TEACHER".equals(role)
                    ? "Your teacher account is waiting for admin approval."
                    : "Your account has been deactivated.");
        }
        if (BCrypt.checkpw(password, user.getPasswordHash())) {
            user.setRole(normalizeRole(user.getRole()));
            return user;
        }
        return null;
    }

    public User googleLogin(String email) throws SQLException {
        if (email == null || email.isBlank()) {
            return null;
        }
        User user = userDAO.findByEmail(email.trim());
        if (user == null) {
            return null;
        }
        ensureUserCanLogin(user);
        user.setRole(normalizeRole(user.getRole()));
        return user;
    }

    public User googleRegister(String name, String email, String role) throws SQLException {
        if (name == null || name.isBlank() || email == null || email.isBlank() || role == null || role.isBlank()) {
            throw new IllegalArgumentException("Name, email, and role are required.");
        }
        String normalizedRole = normalizeRole(role);
        if ("ADMIN".equals(normalizedRole)) {
            throw new IllegalArgumentException("Admin accounts can only be created by an existing administrator.");
        }
        User existingUser = userDAO.findByEmail(email.trim());
        if (existingUser != null) {
            ensureUserCanLogin(existingUser);
            existingUser.setRole(normalizeRole(existingUser.getRole()));
            return existingUser;
        }

        String passwordHash = BCrypt.hashpw("GOOGLE:" + email.trim() + ":" + System.nanoTime(), BCrypt.gensalt());
        User user = new User(name.trim(), email.trim(), passwordHash, normalizedRole);
        if ("TEACHER".equals(normalizedRole)) {
            user.setActive(false);
        }
        userDAO.save(user);
        return user;
    }

    private void ensureUserCanLogin(User user) {
        if (!user.isActive()) {
            String role = normalizeRole(user.getRole());
            throw new IllegalStateException("TEACHER".equals(role)
                    ? "Your teacher account is waiting for admin approval."
                    : "Your account has been deactivated.");
        }
    }

    private String normalizeRole(String role) {
        String normalized = role == null ? "" : role.trim().toUpperCase();
        if (!"ADMIN".equals(normalized) && !"TEACHER".equals(normalized) && !"STUDENT".equals(normalized)) {
            throw new IllegalArgumentException("Role must be ADMIN, TEACHER, or STUDENT.");
        }
        return normalized;
    }
}
