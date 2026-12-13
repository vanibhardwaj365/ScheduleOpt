package com.scheduleopt.service;

import com.scheduleopt.dao.UserDAO;
import com.scheduleopt.model.User;
import com.scheduleopt.util.PasswordUtil;
import com.scheduleopt.util.ValidationUtil;
import java.sql.SQLException;
import java.time.LocalTime;

/**
 * Handles user registration, login authentication, and work-hour preferences.
 */
public class AuthService {
    private final UserDAO userDAO;

    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public User register(String fullName, String username, String email, String password) throws SQLException {
        if (ValidationUtil.isBlank(fullName) || fullName.trim().length() < 2) {
            throw new IllegalArgumentException("Full name must be at least 2 characters.");
        }
        if (!ValidationUtil.isValidUsername(username)) {
            throw new IllegalArgumentException("Username must be 3-30 characters (letters, numbers, _, ., -).");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }

        String cleanUsername = username.trim();
        String cleanEmail = email.trim().toLowerCase();

        if (userDAO.existsByUsername(cleanUsername)) {
            throw new IllegalArgumentException("Username is already taken.");
        }
        if (userDAO.existsByEmail(cleanEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword(password, salt);

        User user = new User();
        user.setFullName(fullName.trim());
        user.setUsername(cleanUsername);
        user.setEmail(cleanEmail);
        user.setSalt(salt);
        user.setPasswordHash(hash);
        user.setWorkStartTime(LocalTime.of(9, 0));
        user.setWorkEndTime(LocalTime.of(21, 0));

        return userDAO.createUser(user);
    }

    public User login(String identifier, String password) throws SQLException {
        if (ValidationUtil.isBlank(identifier) || ValidationUtil.isBlank(password)) {
            throw new IllegalArgumentException("Username/email and password are required.");
        }
        User user = userDAO.findByUsernameOrEmail(identifier.trim());
        if (user == null || !PasswordUtil.verifyPassword(password, user.getPasswordHash(), user.getSalt())) {
            throw new IllegalArgumentException("Invalid username/email or password.");
        }
        return user;
    }

    public User getUserById(int userId) throws SQLException {
        return userDAO.findById(userId);
    }

    public void updateWorkHours(int userId, LocalTime workStart, LocalTime workEnd) throws SQLException {
        if (workStart == null || workEnd == null || !workEnd.isAfter(workStart)) {
            throw new IllegalArgumentException("End time must be after start time.");
        }
        userDAO.updateWorkHours(userId, workStart, workEnd);
    }
}
