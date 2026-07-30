package chessgame.dto;

// 1. Lớp DTO (Data Transfer Object) để nhận/gửi thông tin tin nhắn chat
public class ChatMessage {
    // 2. ID của trận đấu
    private Long matchId;
    // 3. Tên người gửi tin nhắn
    private String sender;
    // 4. Nội dung tin nhắn
    private String content;
    // 5. Thời gian gửi tin nhắn (mặc định là thời điểm hiện tại)
    private long timestamp = System.currentTimeMillis();

    // 6. Constructor không tham số
    public ChatMessage() {
    }

    // 7. Constructor với các tham số
    public ChatMessage(Long matchId, String sender, String content) {
        this.matchId = matchId;
        this.sender = sender;
        this.content = content;
    }

    // 8. Các phương thức getter và setter
    public Long getMatchId() {
        return matchId;
    }

    public void setMatchId(Long matchId) {
        this.matchId = matchId;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}