package service;

import model.RequestStatus;
import model.Review;
import model.Skill;
import model.SkillRequest;
import model.SkillType;
import model.User;
import model.UserSkill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * MEMBER C - reports built with lambdas, the Stream API and Collectors.
 * All methods are plain functions on Lists (no database inside), so they are easy to test and explain.
 */
public class AnalyticsService {

    /** Most-taught skills: filter -> groupingBy+counting -> sorted -> limit. */
    public static List<Map.Entry<String, Long>> topTaughtSkills(List<UserSkill> all, int n) {
        return all.stream()
                .filter(us -> us.getType() == SkillType.TEACH)
                .collect(Collectors.groupingBy(UserSkill::getSkillName, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(n)
                .collect(Collectors.toList());
    }

    /** branch -> number of students (missing branch counts as "Unknown"). */
    public static Map<String, Long> usersByBranch(List<User> users) {
        return users.stream()
                .filter(u -> !u.isAdmin())
                .collect(Collectors.groupingBy(u -> u.getBranch() == null ? "Unknown" : u.getBranch(),
                        TreeMap::new, Collectors.counting()));
    }

    public static Map<RequestStatus, Long> requestsByStatus(List<SkillRequest> requests) {
        return requests.stream()
                .collect(Collectors.groupingBy(SkillRequest::getStatus, () -> new EnumMap<>(RequestStatus.class),
                        Collectors.counting()));
    }

    /** count / average / min / max of all ratings in one pass. */
    public static DoubleSummaryStatistics ratingStats(List<Review> reviews) {
        return reviews.stream().collect(Collectors.summarizingDouble(Review::getRating));
    }

    /** partitioningBy: true = students who sent or received at least one request, false = idle students. */
    public static Map<Boolean, List<User>> activeVsIdle(List<User> users, List<SkillRequest> requests) {
        Set<Integer> activeIds = new HashSet<>();
        requests.forEach(r -> {
            activeIds.add(r.getSenderId());
            activeIds.add(r.getReceiverId());
        });
        return users.stream()
                .filter(u -> !u.isAdmin())
                .collect(Collectors.partitioningBy(u -> activeIds.contains(u.getId())));
    }

    /** category -> skills, categories in A-Z order (TreeMap). */
    public static Map<String, List<Skill>> skillsByCategory(List<Skill> skills) {
        return skills.stream().collect(Collectors.groupingBy(Skill::getCategory, TreeMap::new, Collectors.toList()));
    }

    /** Leaderboard rows {rank, name, exchanges, badges, points}; points = 10 per exchange + 5 per badge. */
    public static List<String[]> leaderboard(List<User> users, Map<Integer, Integer> exchanges,
                                             Map<Integer, Integer> badges, int top) {
        record Row(String name, int ex, int bd, int points) { }
        List<Row> rows = users.stream()
                .filter(u -> !u.isAdmin())
                .map(u -> {
                    int ex = exchanges.getOrDefault(u.getId(), 0);
                    int bd = badges.getOrDefault(u.getId(), 0);
                    return new Row(u.getFullName(), ex, bd, ex * 10 + bd * 5);
                })
                .sorted(Comparator.comparingInt(Row::points).reversed().thenComparing(Row::name))
                .limit(top)
                .collect(Collectors.toList());

        List<String[]> table = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            table.add(new String[]{String.valueOf(i + 1), r.name(), String.valueOf(r.ex()),
                    String.valueOf(r.bd()), String.valueOf(r.points())});
        }
        return table;
    }
}
