import dao.BadgeDAO;
import dao.FriendDAO;
import dao.LearnedDAO;
import dao.MessageDAO;
import dao.NotificationDAO;
import dao.RequestDAO;
import dao.ReviewDAO;
import dao.SkillDAO;
import dao.UserDAO;
import dao.UserSkillDAO;
import db.DBConnection;
import db.DbInfo;
import exception.ChatLockedException;
import model.RequestStatus;
import model.Review;
import model.Skill;
import model.SkillRequest;
import model.SkillType;
import model.User;
import service.AnalyticsService;
import service.BadgeService;
import service.MatchService;
import service.ReportService;
import service.SkillImportService;
import util.FileUtil;
import util.PasswordUtil;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;

/**
 * Needs the real MySQL database (after importing sql/schema.sql).
 * It creates 2 temporary students, runs EVERY DAO method and the 3 transactions on them, prints PASS/FAIL
 * for each step and deletes everything it created. Your demo data stays untouched.
 *
 *   java -cp "target/classes;target/test-classes;lib/mysql-connector-j-8.4.0.jar" DaoSmokeTest     (Windows)
 */
public class DaoSmokeTest {
    interface Check { boolean run() throws Exception; }

    private static int passed = 0, failed = 0;
    private static final String SUFFIX = String.valueOf(System.currentTimeMillis() % 1000000);

    private static final UserDAO users = new UserDAO();
    private static final SkillDAO skills = new SkillDAO();
    private static final UserSkillDAO userSkills = new UserSkillDAO();
    private static final RequestDAO requests = new RequestDAO();
    private static final FriendDAO friends = new FriendDAO();
    private static final MessageDAO messages = new MessageDAO();
    private static final NotificationDAO notifications = new NotificationDAO();
    private static final BadgeDAO badges = new BadgeDAO();
    private static final ReviewDAO reviews = new ReviewDAO();
    private static final LearnedDAO learned = new LearnedDAO();

    private static int t1, t2, request1;

    private static void test(String name, Check c) {
        try {
            boolean ok = c.run();
            if (ok) passed++;
            else failed++;
            System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        } catch (Exception e) {
            failed++;
            System.out.println("FAIL  " + name + "   -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    public static void main(String[] args) throws Exception {
        try (Connection con = DBConnection.getConnection()) {
            System.out.println("Connected to " + con.getCatalog() + "\n");
        } catch (Exception e) {
            System.out.println("Cannot connect: " + e.getMessage());
            System.out.println("Check MySQL is running, schema.sql is imported and the password in DBConnection is right.");
            return;
        }
        String importedSkill = "SmokeImp" + SUFFIX;
        File csv = File.createTempFile("smoke", ".csv");
        File report = File.createTempFile("smoke_report", ".csv");
        try {
            usersAndSkills();
            requestFlow();
            chatAndBadges();
            reviewsAndExpiry();
            extras(csv, report, importedSkill);
        } finally {
            // cleanup: users first (ON DELETE CASCADE removes their requests, friends, messages ...), then skills
            try {
                if (t1 > 0) users.delete(t1);
                if (t2 > 0) users.delete(t2);
                Skill imp = skills.findByName(importedSkill);
                if (imp != null) skills.delete(imp.getId());
                Skill tmp = skills.findByName("SmokeSkill" + SUFFIX);
                if (tmp != null) skills.delete(tmp.getId());
            } catch (Exception e) {
                System.out.println("Cleanup problem: " + e.getMessage());
            }
            csv.delete();
            report.delete();
        }
        System.out.println("\n" + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    // ------------------------------------------------------------------ users + skills
    private static void usersAndSkills() {
        test("UserDAO.save creates student 1", () -> {
            t1 = users.save(new User("Smoke One", "smoke1_" + SUFFIX, "s1_" + SUFFIX + "@test.com",
                    PasswordUtil.hash("test123"), "CSE", 2));
            return t1 > 0;
        });
        test("UserDAO.save creates student 2", () -> {
            t2 = users.save(new User("Smoke Two", "smoke2_" + SUFFIX, "s2_" + SUFFIX + "@test.com",
                    PasswordUtil.hash("test123"), "CSE", 3));
            return t2 > 0;
        });
        test("UserDAO.findById / findByUsername", () -> users.findById(t1).getUsername().equals("smoke1_" + SUFFIX)
                && users.findByUsername("smoke2_" + SUFFIX).getId() == t2);
        test("UserDAO.login accepts the right password, rejects the wrong one", () ->
                users.login("smoke1_" + SUFFIX, "test123") != null && users.login("smoke1_" + SUFFIX, "nope") == null);
        test("UserDAO.login works for mock data (aman / pass123, admin / admin123)", () ->
                users.login("aman", "pass123") != null && users.login("admin", "admin123").isAdmin());
        test("UserDAO.usernameOrEmailExists", () -> users.usernameOrEmailExists("smoke1_" + SUFFIX, "x@x.com")
                && !users.usernameOrEmailExists("zzz_" + SUFFIX, "zzz_" + SUFFIX + "@x.com"));
        test("UserDAO.updateProfile + changePassword", () -> {
            User u = users.findById(t1);
            u.setBio("smoke bio");
            u.setYearOfStudy(4);
            String h = PasswordUtil.hash("newpass1");
            return users.updateProfile(u) && users.changePassword(t1, h)
                    && users.findById(t1).getBio().equals("smoke bio") && users.login("smoke1_" + SUFFIX, "newpass1") != null;
        });
        test("UserDAO.findAll returns the 29 mock users or more", () -> users.findAll().size() >= 29);
        test("UserDAO.searchTeachers finds Java teachers", () -> !users.searchTeachers("Java", t1).isEmpty());

        test("SkillDAO.save / findByName / findById / findAll / delete", () -> {
            int id = skills.save(skillOf("SmokeSkill" + SUFFIX, "Other"));
            boolean ok = skills.findByName("SmokeSkill" + SUFFIX).getId() == id && skills.findById(id) != null
                    && skills.findAll().size() >= 36;
            return ok && skills.delete(id) && skills.findById(id) == null;
        });
        test("SkillDAO.save rejects a duplicate name (SQLState 23000)", () -> {
            try {
                skills.save(skillOf("Java", "Programming"));
                return false;
            } catch (java.sql.SQLException e) {
                return "23000".equals(e.getSQLState());
            }
        });

        // student 1 teaches Java(1), wants Python(2);  student 2 teaches Python(2), wants Java(1)
        test("UserSkillDAO.add (TEACH and LEARN) for both students", () ->
                userSkills.add(t1, 1, SkillType.TEACH, "ADVANCED", "smoke") && userSkills.add(t1, 2, SkillType.LEARN, null, null)
                        && userSkills.add(t2, 2, SkillType.TEACH, "BEGINNER", null) && userSkills.add(t2, 1, SkillType.LEARN, null, null));
        test("UserSkillDAO.add twice is ignored (INSERT IGNORE returns false)", () ->
                !userSkills.add(t1, 1, SkillType.TEACH, "ADVANCED", "smoke"));
        test("UserSkillDAO.listByUser / listAll", () -> userSkills.listByUser(t1).size() == 2 && userSkills.listAll().size() >= 113);
        test("UserSkillDAO.remove", () -> userSkills.add(t1, 5, SkillType.LEARN, null, null)
                && userSkills.remove(t1, 5, SkillType.LEARN) && userSkills.listByUser(t1).size() == 2);
        test("MatchService.topMatches (thread pool) ranks student 2 for student 1 with score 40", () -> {
            List<model.Match> m = new MatchService().topMatches(users.findById(t1), 50);
            return m.stream().anyMatch(x -> x.getUserId() == t2 && x.getScore() == 40);
        });
    }

    private static Skill skillOf(String name, String cat) {
        Skill s = new Skill();
        s.setName(name);
        s.setCategory(cat);
        return s;
    }

    // ------------------------------------------------------------------ request life cycle (transactions)
    private static void requestFlow() {
        test("RequestDAO.save a PENDING request (student 1 -> 2)", () -> {
            SkillRequest r = new SkillRequest();
            r.setSenderId(t1);
            r.setReceiverId(t2);
            r.setWantedSkillId(2);
            r.setOfferedSkillId(1);
            r.setMessage("Smoke test intro message");
            request1 = requests.save(r);
            return request1 > 0;
        });
        test("RequestDAO.findById has joined names", () -> {
            SkillRequest r = requests.findById(request1);
            return r.getStatus() == RequestStatus.PENDING && r.getSenderName().equals("Smoke One")
                    && "Python".equals(r.getWantedSkill()) && "Java".equals(r.getOfferedSkill());
        });
        test("RequestDAO.existsOpen detects the duplicate", () -> requests.existsOpen(t1, t2, 2) && !requests.existsOpen(t2, t1, 2));
        test("RequestDAO.findReceived / findSent", () -> requests.findReceived(t2, RequestStatus.PENDING).size() == 1
                && requests.findSent(t1).size() == 1);
        test("Chat is LOCKED before accept (ChatLockedException)", () -> {
            try {
                messages.send(t1, t2, "too early");
                return false;
            } catch (ChatLockedException e) {
                return true;
            }
        });
        test("FriendDAO.areFriends is false before accept", () -> !friends.areFriends(t1, t2));
        test("RequestDAO.accept by the WRONG user returns false (nothing changes)", () -> !requests.accept(request1, t1));
        test("RequestDAO.accept (TRANSACTION) returns true", () -> requests.accept(request1, t2));
        test("accept created 2 friend rows, status ACCEPTED, notification for sender", () ->
                friends.areFriends(t1, t2) && friends.areFriends(t2, t1)
                        && requests.findById(request1).getStatus() == RequestStatus.ACCEPTED
                        && notifications.latest(t1, 5).stream().anyMatch(n -> n.getType().equals("ACCEPTED")));
        test("accept twice returns false (already answered)", () -> !requests.accept(request1, t2));
        test("FriendDAO.friendsOf / countFriends", () -> friends.friendsOf(t1).size() == 1 && friends.countFriends(t2) == 1);
        test("RequestDAO.findActive shows the accepted exchange", () -> requests.findActive(t1).size() == 1);
    }

    // ------------------------------------------------------------------ chat + complete + badges
    private static void chatAndBadges() {
        test("MessageDAO.send works after accept", () -> {
            messages.send(t1, t2, "hello from smoke test");
            messages.send(t2, t1, "hi back");
            return true;
        });
        test("MessageDAO.conversation (oldest first, with sender names)", () -> {
            var c = messages.conversation(t1, t2, 10);
            return c.size() == 2 && c.get(0).getText().startsWith("hello") && c.get(1).getSenderName().equals("Smoke Two");
        });
        test("MessageDAO unread / markRead / countSentBy / maxIdFor / newerThan", () ->
                messages.unreadCount(t2) == 1 && messages.markRead(t2, t1) == 1 && messages.unreadCount(t2) == 0
                        && messages.countSentBy(t1) == 1 && messages.maxIdFor(t2) > 0 && messages.newerThan(t2, 0).size() == 1);
        test("NotificationDAO add / latest / newerThan / countUnread / maxId / markAllRead", () -> {
            notifications.add(t1, "TEST", "smoke notification");
            int before = notifications.countUnread(t1);
            boolean ok = before >= 2 && notifications.latest(t1, 10).size() >= 2 && notifications.maxId(t1) > 0
                    && !notifications.newerThan(t1, 0).isEmpty();
            notifications.markAllRead(t1);
            return ok && notifications.countUnread(t1) == 0;
        });
        test("RequestDAO.complete (TRANSACTION): status COMPLETED + 2 skills_learned rows", () -> {
            boolean done = requests.complete(request1, t1);
            return done && requests.findById(request1).getStatus() == RequestStatus.COMPLETED
                    && learned.countLearned(t1) == 1 && learned.countTaught(t1) == 1
                    && learned.learnedBy(t1).get(0)[0].equals("Python") && learned.learnedBy(t2).get(0)[0].equals("Java");
        });
        test("RequestDAO.complete twice returns false", () -> !requests.complete(request1, t1));
        test("LearnedDAO.exchangesPerUser counts both students", () -> learned.exchangesPerUser().get(t1) == 2);
        test("BadgeService awards Newcomer + First Swap, a second call awards nothing", () -> {
            List<String> first = new BadgeService().checkAndAward(t1);
            List<String> second = new BadgeService().checkAndAward(t1);
            return first.contains("Newcomer") && first.contains("First Swap") && second.isEmpty()
                    && badges.badgesOf(t1).size() == 2;
        });
        test("BadgeDAO findAll(6) / findById / badgeCounts / award is unique", () ->
                badges.findAll().size() >= 6 && badges.findById(1) != null && badges.badgeCounts().containsKey(t1)
                        && !badges.award(t1, 1));
    }

    // ------------------------------------------------------------------ reviews, decline/cancel, expiry
    private static void reviewsAndExpiry() {
        test("RequestDAO.findToReview lists the completed exchange", () -> requests.findToReview(t1).size() == 1);
        test("ReviewDAO.save works once, a second review of the same exchange is ignored", () -> {
            Review r = new Review();
            r.setRequestId(request1);
            r.setReviewerId(t1);
            r.setRevieweeId(t2);
            r.setRating(5);
            r.setComment("great");
            boolean first = reviews.save(r);
            return first && !reviews.save(r) && requests.findToReview(t1).isEmpty();
        });
        test("ReviewDAO.avgRating / avgRatings / latestFor / findAll", () -> reviews.avgRating(t2) == 5.0
                && reviews.avgRatings().get(t2) == 5.0 && reviews.latestFor(t2, 5).size() == 1 && reviews.findAll().size() >= 50);

        int[] second = new int[1];
        test("RequestDAO.decline / cancel only work on PENDING requests", () -> {
            SkillRequest r = new SkillRequest();
            r.setSenderId(t1);
            r.setReceiverId(t2);
            r.setWantedSkillId(2);
            r.setOfferedSkillId(1);
            r.setMessage("second");
            second[0] = requests.save(r);
            boolean cancelByReceiver = requests.cancel(second[0], t2);          // wrong user -> false
            boolean declined = requests.decline(second[0], t2);
            boolean cancelAfter = requests.cancel(second[0], t1);               // already declined -> false
            return !cancelByReceiver && declined && !cancelAfter;
        });
        test("RequestDAO.expireOld (TRANSACTION) expires only a very old request and notifies its sender", () -> {
            SkillRequest r = new SkillRequest();
            r.setSenderId(t1);
            r.setReceiverId(t2);
            r.setWantedSkillId(2);
            r.setOfferedSkillId(1);
            r.setMessage("ancient request");
            int id = requests.save(r);
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(
                         "UPDATE requests SET created_at = NOW() - INTERVAL 200000 DAY WHERE request_id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
            int n = requests.expireOld(100000);      // far bigger than any mock request, so only ours qualifies
            return n == 1 && requests.findById(id).getStatus() == RequestStatus.EXPIRED
                    && notifications.latest(t1, 5).stream().anyMatch(x -> x.getType().equals("EXPIRED"));
        });
        test("RequestDAO.delete", () -> requests.delete(second[0]) && requests.findById(second[0]) == null);
    }

    // ------------------------------------------------------------------ analytics, metadata, files
    private static void extras(File csv, File report, String importedSkill) {
        test("AnalyticsService on real data (top skills, branches, statuses, active/idle)", () -> {
            var all = userSkills.listAll();
            var reqs = requests.findAll();
            var us = users.findAll();
            return !AnalyticsService.topTaughtSkills(all, 5).isEmpty() && !AnalyticsService.usersByBranch(us).isEmpty()
                    && AnalyticsService.requestsByStatus(reqs).containsKey(RequestStatus.COMPLETED)
                    && AnalyticsService.ratingStats(reviews.findAll()).getCount() >= 50
                    && AnalyticsService.activeVsIdle(us, reqs).get(true).size() > 10
                    && AnalyticsService.leaderboard(us, learned.exchangesPerUser(), badges.badgeCounts(), 10).size() == 10;
        });
        test("DbInfo: 11 tables, users has 12 columns, rowCount works, unknown table rejected", () -> {
            boolean rejected = false;
            try {
                DbInfo.columnsOf("users; DROP TABLE users");
            } catch (java.sql.SQLException e) {
                rejected = true;
            }
            return DbInfo.tableNames().size() == 11 && DbInfo.columnsOf("users").size() == 12
                    && DbInfo.rowCount("skills") >= 35 && DbInfo.overview().size() == 5 && rejected;
        });
        test("SkillImportService: 1 added, 1 skipped, 1 invalid", () -> {
            FileUtil.writeLines(csv.getPath(), List.of("skill_name,category", importedSkill + ",Programming",
                    "Java,Programming", "BadRowNoCategory"));
            return new SkillImportService().importFile(csv.getPath()).equals("added 1, skipped 1 (already exist), invalid 1");
        });
        test("ReportService exports one CSV row per student plus a header", () -> {
            int n = new ReportService().exportUserReport(report.getPath());
            return n >= 28 && FileUtil.readLines(report.getPath()).size() == n + 1;
        });
        test("UserDAO.delete cascades (student 2's data disappears with them)", () -> {
            boolean ok = users.delete(t2) && users.findById(t2) == null && !friends.areFriends(t1, t2);
            t2 = 0;
            return ok;
        });
    }
}
