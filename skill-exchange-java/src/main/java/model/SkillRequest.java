package model;

import java.time.LocalDateTime;

public class SkillRequest implements Displayable {
    private int id;
    private int senderId;
    private int receiverId;
    private int wantedSkillId;
    private int offeredSkillId;
    private String message;
    private RequestStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime respondedAt;
    private LocalDateTime completedAt;
    private String senderName;
    private String receiverName;
    private String wantedSkill;
    private String offeredSkill;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getSenderId() { return senderId; }
    public void setSenderId(int senderId) { this.senderId = senderId; }
    public int getReceiverId() { return receiverId; }
    public void setReceiverId(int receiverId) { this.receiverId = receiverId; }
    public int getWantedSkillId() { return wantedSkillId; }
    public void setWantedSkillId(int wantedSkillId) { this.wantedSkillId = wantedSkillId; }
    public int getOfferedSkillId() { return offeredSkillId; }
    public void setOfferedSkillId(int offeredSkillId) { this.offeredSkillId = offeredSkillId; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getWantedSkill() { return wantedSkill; }
    public void setWantedSkill(String wantedSkill) { this.wantedSkill = wantedSkill; }
    public String getOfferedSkill() { return offeredSkill; }
    public void setOfferedSkill(String offeredSkill) { this.offeredSkill = offeredSkill; }

    @Override
    public String toDisplay() {
        return "#" + id + " " + senderName + " -> " + receiverName + " | wants " + wantedSkill + ", offers " + offeredSkill + " [" + status + "]";
    }
}
