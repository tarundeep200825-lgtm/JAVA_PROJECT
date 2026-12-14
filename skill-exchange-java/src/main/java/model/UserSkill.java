package model;

public class UserSkill implements Displayable {
    private int id;
    private int userId;
    private int skillId;
    private String skillName;
    private SkillType type;
    private String level;
    private String description;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public int getSkillId() { return skillId; }
    public void setSkillId(int skillId) { this.skillId = skillId; }
    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }
    public SkillType getType() { return type; }
    public void setType(SkillType type) { this.type = type; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Override
    public String toDisplay() {
        return skillName + (level == null ? "" : " [" + level + "]");
    }
}
