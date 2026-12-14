package model;

import java.util.List;

/** Result of the smart-match score between two students. */
public class Match {
    private final int userId;
    private final String name;
    private final int score;
    private final List<String> theyTeachYou;   // skills you want that they teach
    private final List<String> youTeachThem;   // skills they want that you teach

    public Match(int userId, String name, int score, List<String> theyTeachYou, List<String> youTeachThem) {
        this.userId = userId;
        this.name = name;
        this.score = score;
        this.theyTeachYou = theyTeachYou;
        this.youTeachThem = youTeachThem;
    }

    public int getUserId() { return userId; }
    public String getName() { return name; }
    public int getScore() { return score; }
    public List<String> getTheyTeachYou() { return theyTeachYou; }
    public List<String> getYouTeachThem() { return youTeachThem; }
}
