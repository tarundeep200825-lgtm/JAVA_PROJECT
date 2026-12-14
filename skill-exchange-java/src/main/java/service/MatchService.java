package service;

import dao.UserDAO;
import dao.UserSkillDAO;
import model.Match;
import model.SkillType;
import model.User;
import model.UserSkill;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

/**
 * MEMBER A - Smart Match.
 * One Callable per candidate computes a score; a fixed thread pool runs them in parallel;
 * Future.get() collects the results.
 */
public class MatchService {
    private final UserDAO userDAO = new UserDAO();
    private final UserSkillDAO userSkillDAO = new UserSkillDAO();

    public List<Match> topMatches(User me, int limit) throws SQLException, InterruptedException, ExecutionException {
        List<User> students = userDAO.findAll().stream()
                .filter(u -> !u.isAdmin() && u.getId() != me.getId())
                .collect(Collectors.toList());
        Map<Integer, List<UserSkill>> skillsByUser = userSkillDAO.listAll().stream()
                .collect(Collectors.groupingBy(UserSkill::getUserId));
        List<UserSkill> mine = skillsByUser.getOrDefault(me.getId(), new ArrayList<>());

        List<Callable<Match>> tasks = new ArrayList<>();
        for (User other : students) {
            List<UserSkill> theirs = skillsByUser.getOrDefault(other.getId(), new ArrayList<>());
            tasks.add(() -> score(other, mine, theirs));           // lambda = one Callable task
        }

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Match>> futures = pool.invokeAll(tasks);   // run all tasks, wait for all
            List<Match> result = new ArrayList<>();
            for (Future<Match> f : futures) {
                Match m = f.get();                                 // result of one task
                if (m.getScore() > 0) result.add(m);
            }
            result.sort(Comparator.comparingInt(Match::getScore).reversed().thenComparing(Match::getName));
            return result.subList(0, Math.min(limit, result.size()));
        } finally {
            pool.shutdown();                                       // always stop the pool
        }
    }

    /**
     * Pure logic (no database): 10 points for every skill I want that they teach, 10 for every skill they want
     * that I teach, +20 bonus if the swap works in BOTH directions.
     */
    public static Match score(User other, List<UserSkill> mine, List<UserSkill> theirs) {
        List<String> theyTeachYou = overlap(theirs, SkillType.TEACH, mine, SkillType.LEARN);
        List<String> youTeachThem = overlap(mine, SkillType.TEACH, theirs, SkillType.LEARN);
        int score = 10 * (theyTeachYou.size() + youTeachThem.size());
        if (!theyTeachYou.isEmpty() && !youTeachThem.isEmpty()) score += 20;
        return new Match(other.getId(), other.getFullName(), score, theyTeachYou, youTeachThem);
    }

    /** Skill names that appear in list A with type A-type and in list B with type B-type. */
    private static List<String> overlap(List<UserSkill> a, SkillType typeA, List<UserSkill> b, SkillType typeB) {
        List<Integer> wantedIds = b.stream().filter(s -> s.getType() == typeB)
                .map(UserSkill::getSkillId).collect(Collectors.toList());
        return a.stream().filter(s -> s.getType() == typeA && wantedIds.contains(s.getSkillId()))
                .map(UserSkill::getSkillName).sorted().collect(Collectors.toList());
    }
}
