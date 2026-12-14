package ui;

import dao.NotificationDAO;
import dao.LearnedDAO;
import dao.RequestDAO;
import dao.ReviewDAO;
import dao.UserDAO;
import dao.UserSkillDAO;
import exception.DuplicateRequestException;
import model.RequestStatus;
import model.Review;
import model.SkillRequest;
import model.SkillType;
import model.User;
import model.UserSkill;
import service.ActivityLogger;
import service.BadgeService;
import util.Console;
import util.TimeUtil;
import util.Validator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** MEMBER B - the exchange life cycle: send -> accept/decline -> complete -> review. */
public class ExchangeMenu implements Menu {
    private final UserDAO userDAO = new UserDAO();
    private final UserSkillDAO userSkillDAO = new UserSkillDAO();
    private final RequestDAO requestDAO = new RequestDAO();
    private final ReviewDAO reviewDAO = new ReviewDAO();
    private final LearnedDAO learnedDAO = new LearnedDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final BadgeService badgeService = new BadgeService();
    private final ActivityLogger logger = ActivityLogger.getInstance();

    @Override
    public void run(User me) {
        while (true) {
            Console.header("EXCHANGE REQUESTS");
            Console.menu("1. Send a request", "2. Requests I received (accept / decline)",
                    "3. Requests I sent (cancel)", "4. Active exchanges (mark complete)",
                    "5. Review a finished exchange", "6. My learning history", "7. Back");
            int choice = Console.askInt("Choose: ", 1, 7);
            try {
                switch (choice) {
                    case 1 -> {
                        int id = Console.askInt("Student ID (find it using Search): ", 1, Integer.MAX_VALUE);
                        sendRequest(me, id);
                    }
                    case 2 -> received(me);
                    case 3 -> sent(me);
                    case 4 -> active(me);
                    case 5 -> review(me);
                    case 6 -> history(me);
                    default -> { return; }
                }
            } catch (SQLException e) {
                Console.dbError(e);
            }
        }
    }

    // ---------------------------------------------------------------- send
    /** Also called from SearchMenu after a search. */
    public void sendRequest(User me, int targetId) throws SQLException {
        User target = userDAO.findById(targetId);
        if (target == null || target.isAdmin() || target.getId() == me.getId()) {
            Console.error("Please choose another student.");
            return;
        }
        List<UserSkill> theirTeach = skillsOf(targetId, SkillType.TEACH);
        if (theirTeach.isEmpty()) {
            Console.error(target.getFullName() + " does not teach anything yet.");
            return;
        }
        List<UserSkill> myTeach = skillsOf(me.getId(), SkillType.TEACH);
        if (myTeach.isEmpty()) {
            Console.error("Add at least one skill you can teach first (Profile menu). A swap needs both sides.");
            return;
        }

        Console.info(target.getFullName() + " teaches:");
        int wantedId = pickSkill(theirTeach, "Skill you want to learn (ID, 0 = cancel): ");
        if (wantedId == 0) return;
        Console.info("You teach:");
        int offeredId = pickSkill(myTeach, "Skill you offer in return (ID, 0 = cancel): ");
        if (offeredId == 0) return;

        String msg = Console.askRequired("Write ONE intro message (chat unlocks after they accept): ");
        if (msg.length() > 200) {
            Console.error("Please keep it under 200 characters.");
            return;
        }
        try {
            if (requestDAO.existsOpen(me.getId(), targetId, wantedId)) {
                throw new DuplicateRequestException("You already have an open request to " + target.getFullName()
                        + " for this skill.");
            }
            SkillRequest r = new SkillRequest();
            r.setSenderId(me.getId());
            r.setReceiverId(targetId);
            r.setWantedSkillId(wantedId);
            r.setOfferedSkillId(offeredId);
            r.setMessage(msg);
            int id = requestDAO.save(r);
            String wantedName = theirTeach.stream().filter(s -> s.getSkillId() == wantedId)
                    .findFirst().get().getSkillName();
            notificationDAO.add(targetId, "REQUEST", me.getFullName() + " sent you a request to learn " + wantedName);
            logger.log("REQUEST_SENT id=" + id + " from=" + me.getId() + " to=" + targetId);
            Console.success("Request #" + id + " sent. Chat unlocks when " + target.getFullName() + " accepts.");
        } catch (DuplicateRequestException e) {
            Console.error(e.getMessage());
        }
    }

    private List<UserSkill> skillsOf(int userId, SkillType type) throws SQLException {
        return userSkillDAO.listByUser(userId).stream().filter(s -> s.getType() == type).toList();
    }

    /** Prints the skills and returns a skill ID that really is in the list (0 = cancel). */
    private int pickSkill(List<UserSkill> options, String prompt) {
        List<String[]> rows = new ArrayList<>();
        for (UserSkill s : options) {
            rows.add(new String[]{String.valueOf(s.getSkillId()), s.getSkillName(), s.getLevel()});
        }
        Console.table(new String[]{"Skill ID", "Skill", "Level"}, rows);
        while (true) {
            int id = Console.askInt(prompt, 0, Integer.MAX_VALUE);
            if (id == 0 || options.stream().anyMatch(s -> s.getSkillId() == id)) return id;
            Console.error("Pick one of the IDs shown above.");
        }
    }

    // ---------------------------------------------------------------- received
    private void received(User me) throws SQLException {
        List<SkillRequest> list = requestDAO.findReceived(me.getId(), RequestStatus.PENDING);
        if (list.isEmpty()) {
            Console.info("No pending requests.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (SkillRequest r : list) {
            rows.add(new String[]{String.valueOf(r.getId()), r.getSenderName(), r.getWantedSkill(), r.getOfferedSkill(),
                    r.getMessage(), TimeUtil.fmt(r.getCreatedAt())});
        }
        Console.table(new String[]{"Req", "From", "Wants to learn", "Offers", "Intro message", "Sent"}, rows);

        int id = Console.askInt("Request ID to answer (0 = back): ", 0, Integer.MAX_VALUE);
        if (id == 0) return;
        Optional<SkillRequest> found = list.stream().filter(r -> r.getId() == id).findFirst();
        if (found.isEmpty()) {
            Console.error("That is not one of your pending requests.");
            return;
        }
        SkillRequest r = found.get();
        int act = Console.askInt("1 = Accept, 2 = Decline, 3 = Back: ", 1, 3);
        if (act == 1) {
            if (requestDAO.accept(id, me.getId())) {
                logger.log("REQUEST_ACCEPTED id=" + id);
                Console.success("Accepted! You and " + r.getSenderName() + " are now friends. Chat is unlocked.");
                showNewBadges(me.getId(), true);
                badgeService.checkAndAward(r.getSenderId());       // sender gets notified if a badge is earned
            } else {
                Console.error("Could not accept (already answered?).");
            }
        } else if (act == 2) {
            if (requestDAO.decline(id, me.getId())) {
                notificationDAO.add(r.getSenderId(), "DECLINED", me.getFullName() + " declined your request.");
                logger.log("REQUEST_DECLINED id=" + id);
                Console.success("Request declined.");
            } else {
                Console.error("Could not decline (already answered?).");
            }
        }
    }

    // ---------------------------------------------------------------- sent
    private void sent(User me) throws SQLException {
        List<SkillRequest> list = requestDAO.findSent(me.getId());
        if (list.isEmpty()) {
            Console.info("You have not sent any request yet.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (SkillRequest r : list) {
            rows.add(new String[]{String.valueOf(r.getId()), r.getReceiverName(), r.getWantedSkill(),
                    r.getOfferedSkill(), r.getStatus().name(), TimeUtil.fmt(r.getCreatedAt())});
        }
        Console.table(new String[]{"Req", "To", "You want", "You offer", "Status", "Sent"}, rows);

        int id = Console.askInt("Request ID to cancel (0 = back): ", 0, Integer.MAX_VALUE);
        if (id == 0) return;
        if (requestDAO.cancel(id, me.getId())) {
            logger.log("REQUEST_CANCELLED id=" + id);
            Console.success("Request cancelled.");
        } else {
            Console.error("Only your own PENDING requests can be cancelled.");
        }
    }

    // ---------------------------------------------------------------- active
    private void active(User me) throws SQLException {
        List<SkillRequest> list = requestDAO.findActive(me.getId());
        if (list.isEmpty()) {
            Console.info("No active exchanges. Accepted requests show up here.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (SkillRequest r : list) {
            rows.add(new String[]{String.valueOf(r.getId()), r.getSenderName() + " <-> " + r.getReceiverName(),
                    r.getWantedSkill() + " / " + r.getOfferedSkill(), TimeUtil.fmt(r.getRespondedAt())});
        }
        Console.table(new String[]{"Req", "Between", "Skills swapped", "Accepted"}, rows);

        int id = Console.askInt("Request ID to mark COMPLETE (0 = back): ", 0, Integer.MAX_VALUE);
        if (id == 0) return;
        Optional<SkillRequest> found = list.stream().filter(r -> r.getId() == id).findFirst();
        if (found.isEmpty()) {
            Console.error("That is not one of your active exchanges.");
            return;
        }
        if (requestDAO.complete(id, me.getId())) {
            logger.log("EXCHANGE_COMPLETED id=" + id);
            Console.success("Exchange completed. Both of you learned a new skill!");
            showNewBadges(me.getId(), true);
            int other = found.get().getSenderId() == me.getId() ? found.get().getReceiverId() : found.get().getSenderId();
            badgeService.checkAndAward(other);
            Console.info("Tip: leave a review (option 5).");
        } else {
            Console.error("Could not complete this exchange.");
        }
    }

    // ---------------------------------------------------------------- review
    private void review(User me) throws SQLException {
        List<SkillRequest> list = requestDAO.findToReview(me.getId());
        if (list.isEmpty()) {
            Console.info("Nothing to review right now.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (SkillRequest r : list) {
            String other = r.getSenderId() == me.getId() ? r.getReceiverName() : r.getSenderName();
            rows.add(new String[]{String.valueOf(r.getId()), other, r.getWantedSkill() + " / " + r.getOfferedSkill(),
                    TimeUtil.fmt(r.getCompletedAt())});
        }
        Console.table(new String[]{"Req", "Review", "Skills", "Completed"}, rows);

        int id = Console.askInt("Request ID to review (0 = back): ", 0, Integer.MAX_VALUE);
        if (id == 0) return;
        Optional<SkillRequest> found = list.stream().filter(r -> r.getId() == id).findFirst();
        if (found.isEmpty()) {
            Console.error("That is not in your list.");
            return;
        }
        int rating = Console.askInt("Rating 1-5: ", 1, 5);
        if (!Validator.isValidRating(rating)) return;
        String comment = Console.ask("Short comment (optional): ");
        if (comment.length() > 200) comment = comment.substring(0, 200);

        SkillRequest r = found.get();
        Review rv = new Review();
        rv.setRequestId(id);
        rv.setReviewerId(me.getId());
        rv.setRevieweeId(r.getSenderId() == me.getId() ? r.getReceiverId() : r.getSenderId());
        rv.setRating(rating);
        rv.setComment(comment.isEmpty() ? null : comment);
        if (reviewDAO.save(rv)) {
            notificationDAO.add(rv.getRevieweeId(), "REVIEW", me.getFullName() + " rated you " + rating + "/5");
            logger.log("REVIEW request=" + id + " rating=" + rating);
            Console.success("Thanks for your review!");
        } else {
            Console.info("You already reviewed this exchange.");
        }
    }

    // ---------------------------------------------------------------- history
    private void history(User me) throws SQLException {
        System.out.println("Skills I learned:");
        Console.table(new String[]{"Skill", "Taught by", "Date"}, learnedDAO.learnedBy(me.getId()));
        System.out.println("Skills I taught:");
        Console.table(new String[]{"Skill", "Taught to", "Date"}, learnedDAO.taughtBy(me.getId()));
    }

    private void showNewBadges(int userId, boolean isMe) throws SQLException {
        for (String b : badgeService.checkAndAward(userId)) {
            if (isMe) Console.success("New badge unlocked: " + b + "!");
        }
    }
}
