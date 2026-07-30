package chessgame.dto;

// 1. Lớp DTO (Data Transfer Object) để nhận/gửi thông tin nước đi qua Socket
public class MoveMessage {
    // 2. ID của trận đấu
    private Long matchId;
    // 3. Ký hiệu đại số chuẩn (Standard Algebraic Notation) của nước đi
    private String san;   // e4, Nf3...
    // 4. Chuỗi FEN (Forsyth-Edwards Notation) biểu diễn trạng thái bàn cờ sau nước đi
    private String fen;
    // 5. Tên người chơi thực hiện nước đi
    private String player; // username
    // 6. Cờ chỉ ra trò chơi đã kết thúc
    private boolean gameOver = false;
    // 7. Thông báo kết thúc trò chơi
    private String gameOverMessage;
    // 8. Kết quả trò chơi (win, lose, draw)
    private String gameResult;
    // 9. Điểm Elo mới của người chơi
    private Integer playerRating;

    // 10. Constructor không tham số
    public MoveMessage() {
    }

    // 11. Constructor với các tham số
    public MoveMessage(Long matchId, String san, String fen, String player) {
        this.matchId = matchId;
        this.san = san;
        this.fen = fen;
        this.player = player;
    }

    // 12. Các phương thức getter và setter
    public Long getMatchId() {
        return matchId;
    }

    public void setMatchId(Long matchId) {
        this.matchId = matchId;
    }

    public String getSan() {
        return san;
    }

    public void setSan(String san) {
        this.san = san;
    }

    public String getFen() {
        return fen;
    }

    public void setFen(String fen) {
        this.fen = fen;
    }

    public String getPlayer() {
        return player;
    }

    public void setPlayer(String player) {
        this.player = player;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.gameOver = gameOver;
    }

    public String getGameOverMessage() {
        return gameOverMessage;
    }

    public void setGameOverMessage(String gameOverMessage) {
        this.gameOverMessage = gameOverMessage;
    }

    public String getGameResult() {
        return gameResult;
    }

    public void setGameResult(String gameResult) {
        this.gameResult = gameResult;
    }

    public Integer getPlayerRating() {
        return playerRating;
    }

    public void setPlayerRating(Integer playerRating) {
        this.playerRating = playerRating;
    }
}