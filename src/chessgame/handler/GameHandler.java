package chessgame.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import chessgame.server.Server;
import chessgame.model.DBAccess;
import java.io.*;
import java.sql.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// Xử lý các yêu cầu HTTP liên quan đến trò chơi như di chuyển, chat, timeout và rời trận
public class GameHandler implements HttpHandler {
    private Server server;
    private DBAccess dbAccess;
    private ConcurrentHashMap<String, String[]> activeMatches;
    private ConcurrentHashMap<String, String> tokenToUser;
    private ConcurrentHashMap<String, String> userToMatch;
    private ConcurrentHashMap<String, CopyOnWriteArrayList<String>> matchMoves;
    private ConcurrentHashMap<String, Boolean> gameOverMatches;

    // Khởi tạo handler xử lý game với tham chiếu đến server chính
    public GameHandler(Server server) {
        this.server = server;
        this.dbAccess = server.getDbAccess();
        this.activeMatches = server.getActiveMatches();
        this.tokenToUser = server.getTokenToUser();
        this.userToMatch = server.getUserToMatch();
        this.matchMoves = server.getMatchMoves();
        this.gameOverMatches = server.getGameOverMatches();
    }

    // Xử lý các yêu cầu HTTP gửi đến endpoint game
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(200, -1);
            return;
        }

        String path = exchange.getRequestURI().getPath();
        
        if (path.contains("/match/") && "GET".equals(exchange.getRequestMethod())) {
            handleMatchInfo(exchange);
        } else if (path.endsWith("/move") && "POST".equals(exchange.getRequestMethod())) {
            handleMove(exchange);
        } else if (path.endsWith("/chat") && "POST".equals(exchange.getRequestMethod())) {
            handleChat(exchange);
        } else if (path.endsWith("/timeout") && "POST".equals(exchange.getRequestMethod())) {
            handleTimeout(exchange);
        } else if (path.endsWith("/leave") && "POST".equals(exchange.getRequestMethod())) {
            handleLeave(exchange);
        } else if (path.endsWith("/history") && "GET".equals(exchange.getRequestMethod())) {
            handleHistory(exchange);
        } else if (path.contains("/replay/") && "GET".equals(exchange.getRequestMethod())) {
            handleReplay(exchange);
        } else {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(405, -1);
        }
    }

    // Trả về thông tin chi tiết của một trận đấu đang diễn ra
    private void handleMatchInfo(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String matchId = path.substring(path.lastIndexOf("/") + 1);
            
            if (activeMatches.containsKey(matchId)) {
                String[] players = activeMatches.get(matchId);
                String player1 = players[0];
                String player2 = players[1];
                int rating1 = getUserRating(player1);
                int rating2 = getUserRating(player2);
                
                String response = "{\"id\":\"" + matchId + "\","
                        + "\"whitePlayer\":{\"id\":1,\"username\":\"" + player1 + "\",\"rating\":" + rating1 + "},"
                        + "\"blackPlayer\":{\"id\":2,\"username\":\"" + player2 + "\",\"rating\":" + rating2 + "},"
                        + "\"result\":\"IN_PROGRESS\","
                        + "\"startedAt\":\"2023-01-01T10:00:00Z\"}";
                sendResponse(exchange, 200, response);
            } else {
                sendResponse(exchange, 404, "{\"status\":\"error\",\"message\":\"Không tìm thấy trận đấu\"}");
            }
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi lấy thông tin trận đấu\"}");
        }
    }

    // Xử lý và lưu trữ nước đi của người chơi trong trận đấu
    private void handleMove(HttpExchange exchange) throws IOException {
        try {
            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes());
            String matchId = "", san = "", fen = "", player = "", gameResult = "";
            boolean gameOver = false;
            
            String[] parts = requestBody.replace("{", "").replace("}", "").replace("\"", "").split(",");
            for (String part : parts) {
                String[] keyValue = part.split(":", 2);
                if (keyValue.length == 2) {
                    String key = keyValue[0].trim();
                    String value = keyValue[1].trim();
                    switch (key) {
                        case "matchId": matchId = value; break;
                        case "san": san = value; break;
                        case "fen": fen = value; break;
                        case "player": player = value; break;
                        case "gameResult": gameResult = value; break;
                        case "gameOver": gameOver = "true".equals(value); break;
                    }
                }
            }
            
            if (matchId.isEmpty() || san.isEmpty() || player.isEmpty()) {
                sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"Thiếu thông tin bắt buộc\"}");
                return;
            }
            
            String moveMessage = "{\"matchId\":\"" + matchId + "\",\"san\":\"" + san + "\",\"fen\":\"" + fen + 
                    "\",\"player\":\"" + player + "\",\"gameOver\":" + gameOver + ",\"gameResult\":\"" + gameResult + "\"}";
            matchMoves.computeIfAbsent(matchId, k -> new CopyOnWriteArrayList<>()).add(moveMessage);
            server.saveMoveToDatabase(matchId, player, san, fen);
            
            if (gameOver && !gameResult.isEmpty()) {
                String[] players = activeMatches.get(matchId);
                if (players != null) {
                    String whitePlayer = players[0];
                    String blackPlayer = players[1];
                    
                    // Xác định kết quả dựa vào gameResult từ client
                    String finalResult;
                    if (gameResult.equals("draw")) {
                        finalResult = "DRAW";
                    } else if (gameResult.equals("win")) {
                        // Người chiến thắng được gửi từ client
                        // Nếu không có thông tin người chiến thắng cụ thể, mặc định người đi nước cuối thắng
                        finalResult = "WHITE_WIN"; // Mặc định
                        if (player.equals(whitePlayer)) {
                            finalResult = "WHITE_WIN";
                        } else if (player.equals(blackPlayer)) {
                            finalResult = "BLACK_WIN";
                        }
                    } else if (gameResult.equals("lose")) {
                        // Người đi nước cuối thua -> đối phương thắng
                        if (player.equals(whitePlayer)) {
                            finalResult = "BLACK_WIN";
                        } else if (player.equals(blackPlayer)) {
                            finalResult = "WHITE_WIN";
                        } else {
                            finalResult = "DRAW"; // Trường hợp mặc định
                        }
                    } else {
                        finalResult = "DRAW";
                    }
                    
                    server.updateEloRatings(matchId, finalResult);
                    activeMatches.remove(matchId);
                    userToMatch.remove(players[0]);
                    userToMatch.remove(players[1]);
                }
            }
            
            sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Đã lưu nước đi\"}");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi lưu nước đi\"}");
        }
    }

    // Xử lý và lưu trữ tin nhắn chat trong trận đấu
    private void handleChat(HttpExchange exchange) throws IOException {
        try {
            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes());
            String matchId = "", username = "", message = "";
            
            String[] parts = requestBody.replace("{", "").replace("}", "").replace("\"", "").split(",");
            for (String part : parts) {
                String[] keyValue = part.split(":", 2);
                if (keyValue.length == 2) {
                    String key = keyValue[0].trim();
                    String value = keyValue[1].trim();
                    switch (key) {
                        case "matchId": matchId = value; break;
                        case "username": username = value; break;
                        case "message": message = value; break;
                    }
                }
            }
            
            if (matchId.isEmpty() || username.isEmpty() || message.isEmpty()) {
                sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"Thiếu thông tin bắt buộc\"}");
                return;
            }
            
            String chatMessage = "{\"matchId\":\"" + matchId + "\",\"username\":\"" + username + 
                    "\",\"message\":\"" + message + "\",\"timestamp\":\"" + System.currentTimeMillis() + "\"}";
            matchMoves.computeIfAbsent(matchId, k -> new CopyOnWriteArrayList<>()).add(chatMessage);
            server.saveChatToDatabase(matchId, username, message);
            sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Đã gửi tin nhắn\"}");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi gửi tin nhắn\"}");
        }
    }

    // Xử lý trường hợp một người chơi bị timeout và xác định người chiến thắng
    private void handleTimeout(HttpExchange exchange) throws IOException {
        try {
            InputStream is = exchange.getRequestBody();
            String requestBody = new String(is.readAllBytes());
            String matchId = "", loser = "", winner = "";
            
            String[] parts = requestBody.replace("{", "").replace("}", "").replace("\"", "").split(",");
            for (String part : parts) {
                String[] keyValue = part.split(":");
                if (keyValue.length == 2) {
                    String key = keyValue[0].trim();
                    String value = keyValue[1].trim();
                    switch (key) {
                        case "matchId": matchId = value; break;
                        case "loser": loser = value; break;
                        case "winner": winner = value; break;
                    }
                }
            }
            
            if (matchId.isEmpty() || loser.isEmpty()) {
                sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"Thiếu thông tin bắt buộc\"}");
                return;
            }
            
            // Nếu không có thông tin winner, mặc định người còn lại là winner
            if (winner.isEmpty()) {
                String[] players = activeMatches.get(matchId);
                if (players != null && players.length == 2) {
                    winner = loser.equals(players[0]) ? players[1] : players[0];
                }
            }
            
            // Cập nhật database
            server.handlePlayerDisconnect(matchId, loser, winner);
            
            // Broadcast thông báo timeout qua WebSocket
            String timeoutMessage = String.format("{\"type\":\"TIMEOUT\",\"loser\":\"%s\",\"winner\":\"%s\",\"message\":\"%s hết thời gian. %s thắng!\"}", 
                loser, winner, loser, winner);
            server.broadcastToMatch("GAME_OVER:" + timeoutMessage, matchId);
            
            // Xóa cả 2 người chơi khỏi userToMatch để họ có thể tìm trận mới
            userToMatch.remove(loser);
            if (!winner.isEmpty()) {
                userToMatch.remove(winner);
            }
            
            // Xóa match khỏi activeMatches
            activeMatches.remove(matchId);
            
            sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Đã cập nhật kết quả\"}");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi cập nhật timeout\"}");
        }
    }

    // Xử lý khi một người chơi rời khỏi trận đấu và xác định người chiến thắng
    private void handleLeave(HttpExchange exchange) throws IOException {
        try {
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                sendResponse(exchange, 401, "{\"status\":\"error\",\"message\":\"Token không hợp lệ\"}");
                return;
            }
            
            String token = authHeader.substring(7);
            if (!tokenToUser.containsKey(token)) {
                sendResponse(exchange, 401, "{\"status\":\"error\",\"message\":\"Token không hợp lệ\"}");
                return;
            }
            
            String username = tokenToUser.get(token);
            String matchId = userToMatch.get(username);
            
            if (matchId != null) {
                String[] players = activeMatches.get(matchId);
                if (players != null) {
                    String opponent = username.equals(players[0]) ? players[1] : players[0];
                    
                    // Kiểm tra xem match đã kết thúc chưa
                    boolean matchAlreadyEnded = isMatchEnded(matchId);
                    
                    // Chỉ cập nhật database và broadcast nếu match chưa kết thúc
                    if (!matchAlreadyEnded) {
                        // Cập nhật database - người rời trận thua, đối phương thắng
                        server.handlePlayerDisconnect(matchId, username, opponent);
                        
                        // Broadcast thông báo người chơi rời trận qua WebSocket
                        String leaveMessage = String.format("{\"type\":\"LEAVE\",\"leaver\":\"%s\",\"winner\":\"%s\",\"message\":\"%s đã rời trận. %s thắng!\"}", 
                            username, opponent, username, opponent);
                        server.broadcastToMatch("GAME_OVER:" + leaveMessage, matchId);
                    }
                    
                    // Xóa cả 2 người chơi khỏi userToMatch để họ có thể tìm trận mới
                    userToMatch.remove(username);
                    userToMatch.remove(opponent);
                }
                
                // Xóa match khỏi activeMatches
                activeMatches.remove(matchId);
            }
            
            sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Đã rời trận đấu\"}");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi rời trận đấu\"}");
        }
    }

    // Kiểm tra xem trận đấu đã kết thúc hay chưa
    private boolean isMatchEnded(String matchId) {
        // Kiểm tra trong memory trước (nhanh hơn và tránh race condition)
        if (gameOverMatches.containsKey(matchId) && gameOverMatches.get(matchId)) {
            return true;
        }
        
        // Nếu không có trong memory, kiểm tra database
        try {
            String matchIdNumber = matchId.replace("match-", "");
            int matchDbId = Integer.parseInt(matchIdNumber);
            
            String sql = "SELECT result FROM matches WHERE id = ?";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setInt(1, matchDbId);
            ResultSet rs = stmt.executeQuery();
            
            if (rs.next()) {
                String result = rs.getString("result");
                // Match đã kết thúc nếu result không phải IN_PROGRESS
                boolean ended = !"IN_PROGRESS".equals(result);
                if (ended) {
                    // Cập nhật vào memory để lần sau nhanh hơn
                    gameOverMatches.put(matchId, true);
                }
                return ended;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    // Lấy lịch sử trận đấu của người chơi
    private void handleHistory(HttpExchange exchange) throws IOException {
        try {
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                sendResponse(exchange, 401, "{\"status\":\"error\",\"message\":\"Token không hợp lệ\"}");
                return;
            }
            
            String token = authHeader.substring(7);
            if (!tokenToUser.containsKey(token)) {
                sendResponse(exchange, 401, "{\"status\":\"error\",\"message\":\"Token không hợp lệ\"}");
                return;
            }
            
            String username = tokenToUser.get(token);
            
            // Lấy user_id
            String sql = "SELECT id FROM users WHERE username = ?";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();
            
            if (!rs.next()) {
                sendResponse(exchange, 404, "{\"status\":\"error\",\"message\":\"Người dùng không tồn tại\"}");
                return;
            }
            
            int userId = rs.getInt("id");
            
            // Lấy lịch sử trận đấu
            String historySql = "SELECT m.id, m.result, m.started_at, m.ended_at, " +
                    "wp.username as white_player, wp.rating as white_rating, " +
                    "bp.username as black_player, bp.rating as black_rating " +
                    "FROM matches m " +
                    "JOIN users wp ON m.white_player_id = wp.id " +
                    "JOIN users bp ON m.black_player_id = bp.id " +
                    "WHERE (m.white_player_id = ? OR m.black_player_id = ?) " +
                    "AND m.result != 'IN_PROGRESS' " +
                    "ORDER BY m.ended_at DESC LIMIT 20";
            
            PreparedStatement historyStmt = dbAccess.prepare(historySql);
            historyStmt.setInt(1, userId);
            historyStmt.setInt(2, userId);
            ResultSet historyRs = historyStmt.executeQuery();
            
            StringBuilder response = new StringBuilder("[");
            boolean first = true;
            
            while (historyRs.next()) {
                if (!first) response.append(",");
                first = false;
                
                int matchId = historyRs.getInt("id");
                String result = historyRs.getString("result");
                String whitePlayer = historyRs.getString("white_player");
                String blackPlayer = historyRs.getString("black_player");
                int whiteRating = historyRs.getInt("white_rating");
                int blackRating = historyRs.getInt("black_rating");
                String startedAt = historyRs.getString("started_at");
                String endedAt = historyRs.getString("ended_at");
                
                // Xác định kết quả cho người chơi hiện tại
                String playerResult = "draw";
                if (result.equals("WHITE_WIN")) {
                    playerResult = whitePlayer.equals(username) ? "win" : "lose";
                } else if (result.equals("BLACK_WIN")) {
                    playerResult = blackPlayer.equals(username) ? "win" : "lose";
                }
                
                response.append("{")
                        .append("\"matchId\":").append(matchId).append(",")
                        .append("\"result\":\"").append(playerResult).append("\",")
                        .append("\"whitePlayer\":\"").append(whitePlayer).append("\",")
                        .append("\"blackPlayer\":\"").append(blackPlayer).append("\",")
                        .append("\"whiteRating\":").append(whiteRating).append(",")
                        .append("\"blackRating\":").append(blackRating).append(",")
                        .append("\"startedAt\":\"").append(startedAt).append("\",")
                        .append("\"endedAt\":\"").append(endedAt).append("\"")
                        .append("}");
            }
            
            response.append("]");
            sendResponse(exchange, 200, response.toString());
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi lấy lịch sử\"}");
        }
    }
    
    // Lấy thông tin replay trận đấu (các nước đi)
    private void handleReplay(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String matchIdStr = path.substring(path.lastIndexOf("/") + 1);
            int matchId = Integer.parseInt(matchIdStr);
            
            // Lấy thông tin trận đấu
            String matchSql = "SELECT m.result, " +
                    "wp.username as white_player, bp.username as black_player " +
                    "FROM matches m " +
                    "JOIN users wp ON m.white_player_id = wp.id " +
                    "JOIN users bp ON m.black_player_id = bp.id " +
                    "WHERE m.id = ?";
            
            PreparedStatement matchStmt = dbAccess.prepare(matchSql);
            matchStmt.setInt(1, matchId);
            ResultSet matchRs = matchStmt.executeQuery();
            
            if (!matchRs.next()) {
                sendResponse(exchange, 404, "{\"status\":\"error\",\"message\":\"Trận đấu không tồn tại\"}");
                return;
            }
            
            String result = matchRs.getString("result");
            String whitePlayer = matchRs.getString("white_player");
            String blackPlayer = matchRs.getString("black_player");
            
            // Lấy các nước đi
            String movesSql = "SELECT san, fen FROM moves WHERE match_id = ? ORDER BY id ASC";
            PreparedStatement movesStmt = dbAccess.prepare(movesSql);
            movesStmt.setInt(1, matchId);
            ResultSet movesRs = movesStmt.executeQuery();
            
            StringBuilder moves = new StringBuilder("[");
            boolean first = true;
            
            while (movesRs.next()) {
                if (!first) moves.append(",");
                first = false;
                
                String san = movesRs.getString("san");
                String fen = movesRs.getString("fen");
                
                moves.append("{")
                        .append("\"san\":\"").append(san).append("\",")
                        .append("\"fen\":\"").append(fen).append("\"")
                        .append("}");
            }
            
            moves.append("]");
            
            String response = "{" +
                    "\"matchId\":" + matchId + "," +
                    "\"whitePlayer\":\"" + whitePlayer + "\"," +
                    "\"blackPlayer\":\"" + blackPlayer + "\"," +
                    "\"result\":\"" + result + "\"," +
                    "\"moves\":" + moves.toString() +
                    "}";
            
            sendResponse(exchange, 200, response);
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi lấy thông tin replay\"}");
        }
    }
    
    // Lấy điểm rating của người chơi từ database
    private int getUserRating(String username) {
        try {
            String sql = "SELECT rating FROM users WHERE username = ?";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getInt("rating");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 1200;
    }

    // Gửi phản hồi HTTP với mã trạng thái và nội dung đã chỉ định
    private void sendResponse(HttpExchange exchange, int code, String response) throws IOException {
        addCORSHeaders(exchange);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(code, response.getBytes().length);
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }

    // Thêm các header CORS để cho phép truy vấn chéo từ frontend
    private static void addCORSHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}