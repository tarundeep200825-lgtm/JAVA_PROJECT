package model;

import java.time.LocalDateTime;

/** One row of the users table. Extends Person (inheritance) and implements Displayable. */
public class User extends Person implements Displayable {
    private String username;
    private String password;      // stored as salt:hash, never plain text
    private Role role = Role.STUDENT;
    private String branch;
    private int yearOfStudy;
    private String bio;
    private String tagline;
    private String availability;
    private LocalDateTime createdAt;

    public User() { }

    /** Used while registering a new student. */
    public User(String fullName, String username, String email, String passwordHash, String branch, int yearOfStudy) {
        setFullName(fullName);
        setEmail(email);
        this.username = username;
        this.password = passwordHash;
        this.branch = branch;
        this.yearOfStudy = yearOfStudy;
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }
    public int getYearOfStudy() { return yearOfStudy; }
    public void setYearOfStudy(int yearOfStudy) { this.yearOfStudy = yearOfStudy; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getTagline() { return tagline; }
    public void setTagline(String tagline) { this.tagline = tagline; }
    public String getAvailability() { return availability; }
    public void setAvailability(String availability) { this.availability = availability; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean isAdmin() { return role == Role.ADMIN; }

    @Override
    public String getRoleLabel() { return isAdmin() ? "Admin" : "Student"; }

    @Override
    public String toDisplay() {
        return getFullName() + " (@" + username + ")" + (branch == null ? "" : ", " + branch);
    }
}
