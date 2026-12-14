package service;

import dao.BadgeDAO;
import dao.FriendDAO;
import dao.LearnedDAO;
import dao.MessageDAO;
import dao.NotificationDAO;
import model.Badge;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** MEMBER C - decides which badges a student has earned (counts from the tables, then INSERT IGNORE). */
public class BadgeService {
    private final BadgeDAO badgeDAO = new BadgeDAO();
    private final LearnedDAO learnedDAO = new LearnedDAO();
    private final FriendDAO friendDAO = new FriendDAO();
    private final MessageDAO messageDAO = new MessageDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    /**
     * Checks every badge rule for one student and awards the missing ones.
     * synchronized: two threads can never run this at the same moment, so no double awarding.
     * Returns the names of badges that were newly earned.
     */
    public synchronized List<String> checkAndAward(int userId) throws SQLException {
        Map<String, Integer> idByName = badgeDAO.findAll().stream()
                .collect(Collectors.toMap(Badge::getName, Badge::getId));

        int learned = learnedDAO.countLearned(userId);
        int taught = learnedDAO.countTaught(userId);
        int friends = friendDAO.countFriends(userId);
        int sent = messageDAO.countSentBy(userId);

        // rule name -> is the rule satisfied?  (Predicate<String> would also work; a Map keeps it readable)
        Map<String, Boolean> rules = new java.util.LinkedHashMap<>();
        rules.put("Newcomer", true);
        rules.put("First Swap", learned + taught >= 1);
        rules.put("Quick Learner", learned >= 3);
        rules.put("Mentor", taught >= 3);
        rules.put("Social Butterfly", friends >= 5);
        rules.put("Chatterbox", sent >= 20);

        Predicate<String> badgeExists = idByName::containsKey;
        List<String> newlyEarned = new ArrayList<>();
        for (Map.Entry<String, Boolean> rule : rules.entrySet()) {
            if (rule.getValue() && badgeExists.test(rule.getKey())
                    && badgeDAO.award(userId, idByName.get(rule.getKey()))) {
                newlyEarned.add(rule.getKey());
                notificationDAO.add(userId, "BADGE", "You earned the '" + rule.getKey() + "' badge!");
                ActivityLogger.getInstance().log("BADGE user=" + userId + " badge=" + rule.getKey());
            }
        }
        return newlyEarned;
    }
}
