package model;

/** Abstract parent: what every person in the portal has. */
public abstract class Person {
    private int id;
    private String fullName;
    private String email;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    /** Each child class decides its own label (polymorphism). */
    public abstract String getRoleLabel();
}
