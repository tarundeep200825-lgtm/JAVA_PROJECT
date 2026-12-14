package ui;

import dao.BadgeDAO;
import dao.FriendDAO;
import dao.ReviewDAO;
import dao.SkillDAO;
import dao.UserDAO;
import dao.UserSkillDAO;
import model.Badge;
import model.Displayable;
import model.Skill;
import model.SkillType;
import model.User;
import model.UserSkill;
import service.AnalyticsService;
import util.Console;
import util.PasswordUtil;
import util.TimeUtil;
import util.Validator;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** MEMBER A - profile screen: view / edit profile, add or remove skills, change password. */
public class ProfileMenu implements Menu {
    private final UserDAO userDAO = new UserDAO();
    private final SkillDAO skillDAO = new SkillDAO();
    private final UserSkillDAO userSkillDAO = new UserSkillDAO();
    private final BadgeDAO badgeDAO = new BadgeDAO();
    private final ReviewDAO reviewDAO = new ReviewDAO();
    private final FriendDAO friendDAO = new FriendDAO();

    @Override
    public void run(User me) {
        while (true) {
            Console.header("MY PROFILE");
            Console.menu("1. View my profile", "2. Edit profile", "3. Add a skill",
                    "4. Remove a skill", "5. Change password", "6. Back");
            int choice = Console.askInt("Choose: ", 1, 6);
            try {
                switch (choice) {
                    case 1 -> showCard(userDAO.findById(me.getId()));
                    case 2 -> editProfile(me);
                    case 3 -> addSkill(me);
                    case 4 -> removeSkill(me);
                    case 5 -> changePassword(me);
                    default -> { return; }
                }
            } catch (SQLException e) {
                Console.dbError(e);
            }
        }
    }

    /** Builds a profile card with a StringBuilder and prints it. Also used by SearchMenu. */
    public void showCard(User u) throws SQLException {
        List<UserSkill> skills = userSkillDAO.listByUser(u.getId());
        double rating = reviewDAO.avgRating(u.getId());
        List<Badge> badges = badgeDAO.badgesOf(u.getId());

        StringBuilder sb = new StringBuilder();
        sb.append("+----------------------------------------------\n");
        sb.append("| ").append(u.getFullName()).append("  (@").append(u.getUsername()).append(")  [")
                .append(u.getRoleLabel()).append("]\n");
        sb.append("| ").append(u.getBranch() == null ? "Branch not set" : u.getBranch())
                .append(u.getYearOfStudy() > 0 ? ", year " + u.getYearOfStudy() : "").append('\n');
        if (u.getTagline() != null) sb.append("| \"").append(u.getTagline()).append("\"\n");
        if (u.getBio() != null) sb.append("| ").append(u.getBio()).append('\n');
        sb.append("| Available: ").append(u.getAvailability() == null ? "-" : u.getAvailability()).append('\n');
        sb.append("| Member since: ").append(TimeUtil.fmt(u.getCreatedAt())).append('\n');
        sb.append("| Rating: ").append(rating == 0 ? "no reviews yet" : String.format("%.1f / 5", rating))
                .append("   Friends: ").append(friendDAO.countFriends(u.getId())).append('\n');
        sb.append("| Teaches: ").append(joined(skills, SkillType.TEACH)).append('\n');
        sb.append("| Wants to learn: ").append(joined(skills, SkillType.LEARN)).append('\n');
        sb.append("| Badges: ").append(badges.isEmpty() ? "none yet"
                : badges.stream().map(Badge::getName).collect(Collectors.joining(", "))).append('\n');
        sb.append("+----------------------------------------------");
        System.out.println(sb);
    }

    private String joined(List<UserSkill> skills, SkillType type) {
        String s = skills.stream().filter(x -> x.getType() == type)
                .map(Displayable::toDisplay).collect(Collectors.joining(", "));
        return s.isEmpty() ? "-" : s;
    }

    private void editProfile(User me) throws SQLException {
        Console.info("Press Enter to keep the current value.");
        String name = Console.ask("Full name [" + me.getFullName() + "]: ");
        if (!name.isEmpty()) {
            if (!Validator.isValidName(name)) {
                Console.error("Name must be 2-40 letters.");
                return;
            }
            me.setFullName(name);
        }
        String branch = Console.ask("Branch [" + nvl(me.getBranch()) + "]: ");
        if (!branch.isEmpty()) me.setBranch(branch.toUpperCase());
        String year = Console.ask("Year of study 1-4 [" + me.getYearOfStudy() + "]: ");
        if (!year.isEmpty()) {
            try {
                int y = Integer.parseInt(year);
                if (y < 1 || y > 4) throw new NumberFormatException();
                me.setYearOfStudy(y);
            } catch (NumberFormatException e) {
                Console.error("Year must be 1 to 4.");
                return;
            }
        }
        String tagline = Console.ask("Tagline [" + nvl(me.getTagline()) + "]: ");
        if (!tagline.isEmpty()) me.setTagline(tagline);
        String bio = Console.ask("Bio [" + nvl(me.getBio()) + "]: ");
        if (!bio.isEmpty()) me.setBio(bio);
        String av = Console.ask("Availability [" + nvl(me.getAvailability()) + "]: ");
        if (!av.isEmpty()) me.setAvailability(av);

        userDAO.updateProfile(me);
        Console.success("Profile updated.");
    }

    private String nvl(String s) { return s == null ? "-" : s; }

    private void addSkill(User me) throws SQLException {
        Map<String, List<Skill>> byCategory = AnalyticsService.skillsByCategory(skillDAO.findAll());   // TreeMap: A-Z
        byCategory.forEach((cat, list) -> System.out.println("  " + cat + ": "
                + list.stream().map(s -> s.getId() + "=" + s.getName()).collect(Collectors.joining(", "))));

        int id = Console.askInt("Skill ID (0 = cancel): ", 0, Integer.MAX_VALUE);
        if (id == 0) return;
        Skill skill = skillDAO.findById(id);
        if (skill == null) {
            Console.error("No skill with that ID.");
            return;
        }
        int t = Console.askInt("1 = I can TEACH it, 2 = I want to LEARN it: ", 1, 2);
        SkillType type = t == 1 ? SkillType.TEACH : SkillType.LEARN;
        String level = null;
        String desc = null;
        if (type == SkillType.TEACH) {
            int l = Console.askInt("Your level (1 Beginner, 2 Intermediate, 3 Advanced): ", 1, 3);
            level = new String[]{"BEGINNER", "INTERMEDIATE", "ADVANCED"}[l - 1];
            desc = Console.ask("What can you teach? (optional): ");
            if (desc.isEmpty()) desc = null;
        }
        if (userSkillDAO.add(me.getId(), id, type, level, desc)) Console.success(skill.getName() + " added as " + type + ".");
        else Console.info("You already have this skill listed.");
    }

    private void removeSkill(User me) throws SQLException {
        List<UserSkill> mine = userSkillDAO.listByUser(me.getId());
        if (mine.isEmpty()) {
            Console.info("You have no skills yet.");
            return;
        }
        for (int i = 0; i < mine.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + mine.get(i).getType() + " - " + mine.get(i).toDisplay());
        }
        int n = Console.askInt("Number to remove (0 = cancel): ", 0, mine.size());
        if (n == 0) return;
        UserSkill s = mine.get(n - 1);
        userSkillDAO.remove(me.getId(), s.getSkillId(), s.getType());
        Console.success("Removed " + s.getSkillName() + ".");
    }

    private void changePassword(User me) throws SQLException {
        String old = Console.askPassword("Current password: ");
        if (!PasswordUtil.verify(old, me.getPassword())) {
            Console.error("Current password is wrong.");
            return;
        }
        String pw = Console.askPassword("New password (min 6 chars): ");
        if (!Validator.isValidPassword(pw)) {
            Console.error("Password must have at least 6 characters.");
            return;
        }
        String hash = PasswordUtil.hash(pw);
        userDAO.changePassword(me.getId(), hash);
        me.setPassword(hash);
        Console.success("Password changed.");
    }
}
