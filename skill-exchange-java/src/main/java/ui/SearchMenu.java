package ui;

import dao.ReviewDAO;
import dao.UserDAO;
import dao.UserSkillDAO;
import model.Match;
import model.SkillType;
import model.User;
import model.UserSkill;
import service.MatchService;
import util.Console;
import util.RecentSearches;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** MEMBER A - search teachers by skill (with filter + sort) and the thread-pool powered Smart Match. */
public class SearchMenu implements Menu {
    private final UserDAO userDAO = new UserDAO();
    private final UserSkillDAO userSkillDAO = new UserSkillDAO();
    private final ReviewDAO reviewDAO = new ReviewDAO();
    private final MatchService matchService = new MatchService();
    private final RecentSearches recent = new RecentSearches();

    @Override
    public void run(User me) {
        while (true) {
            Console.header("SEARCH AND MATCH");
            Console.menu("1. Search students by skill they teach", "2. Smart matches for me",
                    "3. View a student's profile", "4. My recent searches", "5. Back");
            int choice = Console.askInt("Choose: ", 1, 5);
            try {
                switch (choice) {
                    case 1 -> search(me);
                    case 2 -> smartMatch(me);
                    case 3 -> viewProfile();
                    case 4 -> showRecent();
                    default -> { return; }
                }
            } catch (SQLException e) {
                Console.dbError(e);
            } catch (ExecutionException e) {
                Console.error("A match task failed: " + e.getCause());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void search(User me) throws SQLException {
        String keyword = Console.askRequired("Skill to search (e.g. Python): ");
        recent.add(keyword);
        List<User> found = userDAO.searchTeachers(keyword, me.getId());

        // Predicate = a lambda that answers true/false for each student
        Predicate<User> filter = u -> true;
        if (me.getBranch() != null && Console.askYesNo("Only students from your branch (" + me.getBranch() + ")?")) {
            filter = u -> me.getBranch().equalsIgnoreCase(u.getBranch());
        }

        Map<Integer, Double> ratings = reviewDAO.avgRatings();
        Map<Integer, List<UserSkill>> skills = userSkillDAO.listAll().stream()
                .collect(Collectors.groupingBy(UserSkill::getUserId));

        // filter -> sort by rating (highest first) -> collect
        List<User> shown = found.stream()
                .filter(filter)
                .sorted(Comparator.comparingDouble((User u) -> ratings.getOrDefault(u.getId(), 0.0)).reversed())
                .collect(Collectors.toList());

        if (shown.isEmpty()) {
            Console.info("No student teaches '" + keyword + "' (with this filter).");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (User u : shown) {
            String teaches = skills.getOrDefault(u.getId(), new ArrayList<>()).stream()
                    .filter(s -> s.getType() == SkillType.TEACH)
                    .map(UserSkill::getSkillName).collect(Collectors.joining(", "));
            double r = ratings.getOrDefault(u.getId(), 0.0);
            rows.add(new String[]{String.valueOf(u.getId()), u.getFullName(), u.getBranch(),
                    u.getYearOfStudy() == 0 ? "-" : String.valueOf(u.getYearOfStudy()), teaches,
                    r == 0 ? "-" : String.format("%.1f", r)});
        }
        Console.table(new String[]{"ID", "Name", "Branch", "Year", "Teaches", "Rating"}, rows);

        int target = Console.askInt("Send an exchange request to (ID, 0 = back): ", 0, Integer.MAX_VALUE);
        if (target > 0) new ExchangeMenu().sendRequest(me, target);
    }

    private void smartMatch(User me) throws SQLException, InterruptedException, ExecutionException {
        Console.info("Scoring every student in parallel (thread pool + Callable + Future)...");
        List<Match> matches = matchService.topMatches(me, 5);
        if (matches.isEmpty()) {
            Console.info("No matches yet. Add skills you teach and skills you want to learn (Profile menu).");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (Match m : matches) {
            rows.add(new String[]{String.valueOf(m.getUserId()), m.getName(), String.valueOf(m.getScore()),
                    String.join(", ", m.getTheyTeachYou()), String.join(", ", m.getYouTeachThem())});
        }
        Console.table(new String[]{"ID", "Name", "Score", "They can teach you", "You can teach them"}, rows);
        int target = Console.askInt("Send a request to (ID, 0 = back): ", 0, Integer.MAX_VALUE);
        if (target > 0) new ExchangeMenu().sendRequest(me, target);
    }

    private void viewProfile() throws SQLException {
        int id = Console.askInt("Student ID: ", 1, Integer.MAX_VALUE);
        User u = userDAO.findById(id);
        if (u == null || u.isAdmin()) Console.error("No student with that ID.");
        else new ProfileMenu().showCard(u);
    }

    private void showRecent() {
        List<String> list = recent.list();
        if (list.isEmpty()) Console.info("No searches yet in this session.");
        else System.out.println("  Recent: " + String.join(" | ", list));
    }
}
