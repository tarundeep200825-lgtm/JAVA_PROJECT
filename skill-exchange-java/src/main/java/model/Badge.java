package model;

public class Badge implements Displayable {
    private int id;
    private String name;
    private String description;
    private String rule;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRule() { return rule; }
    public void setRule(String rule) { this.rule = rule; }

    @Override
    public String toDisplay() {
        return name + " - " + description;
    }
}
