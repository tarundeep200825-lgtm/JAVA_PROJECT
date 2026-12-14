package service;

import dao.UserDAO;
import model.User;
import util.PasswordUtil;
import util.Validator;

import java.sql.SQLException;

/** MEMBER A - register and login rules (validation first, then the DAO). */
public class AuthService {
    private final UserDAO userDAO = new UserDAO();
    private final BadgeService badgeService = new BadgeService();

    /** Returns an error message, or null when the account was created. */
    public String register(String fullName, String username, String email, String password,
                           String branch, int year) throws SQLException {
        if (!Validator.isValidName(fullName)) return "Name must be 2-40 letters.";
        if (!Validator.isValidUsername(username)) return "Username: 3-20 chars, lowercase letters, digits or _ only.";
        if (!Validator.isValidEmail(email)) return "That email does not look right.";
        if (!Validator.isValidPassword(password)) return "Password must have at least 6 characters.";
        if (userDAO.usernameOrEmailExists(username, email)) return "Username or email is already taken.";

        User u = new User(fullName, username, email, PasswordUtil.hash(password), branch, year);
        int id = userDAO.save(u);
        badgeService.checkAndAward(id);          // gives the Newcomer badge
        ActivityLogger.getInstance().log("REGISTER user=" + username);
        return null;
    }

    /** Returns the logged-in User or null if the credentials are wrong. */
    public User login(String username, String password) throws SQLException {
        User u = userDAO.login(username, password);
        ActivityLogger.getInstance().log((u == null ? "LOGIN_FAILED user=" : "LOGIN user=") + username);
        return u;
    }
}
