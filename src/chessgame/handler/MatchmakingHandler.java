package chessgame.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import chessgame.server.Server;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// Xử lý logic ghép nối người chơi để tạo trận đấu mới
public class MatchmakingHandler implements HttpHandler {
    private Server server;
    private CopyOnWriteArrayList<String> matchmakingQueue;
    private ConcurrentHashMap<String, String[]> activeMatches;
    private ConcurrentHashMap<String, String> tokenToUser;
    private ConcurrentHashMap<String, String> userToMatch;

    // Khởi tạo handler ghép nối với các thành phần cần thiết từ server
    public MatchmakingHandler(Server server, CopyOnWriteArrayList<String> matchmakingQueue,
                              ConcurrentHashMap<String, String[]> activeMatches,
                              ConcurrentHashMap<String, String> tokenToUser,
                              ConcurrentHashMap<String, String> userToMatch) {
        this.server = server;
        this.matchmakingQueue = matchmakingQueue;
        this.activeMatches = activeMatches;
        this.tokenToUser = tokenToUser;
        this.userToMatch = userToMatch;
    }

    // Xử lý các yêu cầu HTTP liên quan đến ghép nối như tham gia, rời khỏi hàng đợi và kiểm tra trạng thái
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(200, -1);
            return;
        }

        String path = exchange.getRequestURI().getPath();
        
        if (path.endsWith("/join") && "POST".equals(exchange.getRequestMethod())) {
            handleJoin(exchange);
        } else if (path.endsWith("/leave") && "POST".equals(exchange.getRequestMethod())) {
            handleLeave(exchange);
        } else if (path.endsWith("/status") && "GET".equals(exchange.getRequestMethod())) {
            handleStatus(exchange);
        } else {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(405, -1);
        }
    }

    // Xử lý yêu cầu tham gia hàng đợi ghép nối từ người chơi
    private void handleJoin(HttpExchange exchange) throws IOException {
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

            if (userToMatch.containsKey(username)) {
                String matchId = userToMatch.get(username);
                String[] players = activeMatches.get(matchId);
                String opponent = "";
                if (players != null) {
                    opponent = username.equals(players[0]) ? players[1] : players[0];
                }
                String response = "{\"status\":\"MATCH_FOUND\",\"matchId\":\"" + matchId + "\",\"opponent\":\"" + opponent + "\"}";
                sendResponse(exchange, 200, response);
                return;
            }

            // Nếu đã trong queue, kiểm tra xem có đủ 2 người để ghép không
            if (matchmakingQueue.contains(username)) {
                if (matchmakingQueue.size() >= 2) {
                    // Có đủ 2 người, tiến hành ghép
                    String player1 = matchmakingQueue.remove(0);
                    String player2 = matchmakingQueue.remove(0);
                    int matchDbId = server.createMatchInDatabase(player1, player2);
                    String matchId = "match-" + matchDbId;
                    activeMatches.put(matchId, new String[]{player1, player2});
                    userToMatch.put(player1, matchId);
                    userToMatch.put(player2, matchId);

                    if (username.equals(player1)) {
                        String response = "{\"status\":\"MATCH_FOUND\",\"matchId\":\"" + matchId + "\",\"opponent\":\"" + player2 + "\"}";
                        sendResponse(exchange, 200, response);
                    } else {
                        String response = "{\"status\":\"MATCH_FOUND\",\"matchId\":\"" + matchId + "\",\"opponent\":\"" + player1 + "\"}";
                        sendResponse(exchange, 200, response);
                    }
                } else {
                    // Chưa đủ 2 người, tiếp tục chờ
                    sendResponse(exchange, 200, "{\"status\":\"WAITING\",\"message\":\"Đang tìm đối thủ\"}");
                }
                return;
            }

            // Chưa có trong queue, thêm vào
            matchmakingQueue.add(username);

            // Kiểm tra ngay sau khi thêm xem có đủ 2 người không
            if (matchmakingQueue.size() >= 2) {
                String player1 = matchmakingQueue.remove(0);
                String player2 = matchmakingQueue.remove(0);
                int matchDbId = server.createMatchInDatabase(player1, player2);
                String matchId = "match-" + matchDbId;
                activeMatches.put(matchId, new String[]{player1, player2});
                userToMatch.put(player1, matchId);
                userToMatch.put(player2, matchId);

                if (username.equals(player1)) {
                    String response = "{\"status\":\"MATCH_FOUND\",\"matchId\":\"" + matchId + "\",\"opponent\":\"" + player2 + "\"}";
                    sendResponse(exchange, 200, response);
                } else {
                    String response = "{\"status\":\"MATCH_FOUND\",\"matchId\":\"" + matchId + "\",\"opponent\":\"" + player1 + "\"}";
                    sendResponse(exchange, 200, response);
                }
            } else {
                sendResponse(exchange, 200, "{\"status\":\"WAITING\",\"message\":\"Đang tìm đối thủ\"}");
            }
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi ghép trận\"}");
        }
    }

    // Xử lý yêu cầu rời khỏi hàng đợi ghép nối từ người chơi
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
            matchmakingQueue.remove(username);
            sendResponse(exchange, 200, "{\"status\":\"LEFT_QUEUE\",\"message\":\"Đã rời hàng đợi\"}");
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi rời hàng đợi\"}");
        }
    }

    // Trả về trạng thái hiện tại của hệ thống ghép nối cho người chơi
    private void handleStatus(HttpExchange exchange) throws IOException {
        try {
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                String response = "{\"waitingUsers\": " + matchmakingQueue.size() + "}";
                sendResponse(exchange, 200, response);
                return;
            }

            String token = authHeader.substring(7);
            if (!tokenToUser.containsKey(token)) {
                String response = "{\"waitingUsers\": " + matchmakingQueue.size() + "}";
                sendResponse(exchange, 200, response);
                return;
            }

            String username = tokenToUser.get(token);
            
            // Kiểm tra nếu user đã có match
            if (userToMatch.containsKey(username)) {
                String matchId = userToMatch.get(username);
                String[] players = activeMatches.get(matchId);
                String opponent = "";
                if (players != null) {
                    opponent = username.equals(players[0]) ? players[1] : players[0];
                }
                String response = "{\"status\":\"MATCH_FOUND\",\"matchId\":\"" + matchId + "\",\"opponent\":\"" + opponent + "\"}";
                sendResponse(exchange, 200, response);
                return;
            }
            
            // Kiểm tra nếu user đang trong queue
            if (matchmakingQueue.contains(username)) {
                String response = "{\"status\":\"WAITING\",\"message\":\"Đang tìm đối thủ\"}";
                sendResponse(exchange, 200, response);
                return;
            }
            
            // User không trong queue và không có match
            String response = "{\"status\":\"IDLE\",\"waitingUsers\": " + matchmakingQueue.size() + "}";
            sendResponse(exchange, 200, response);
        } catch (Exception e) {
            sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi lấy trạng thái ghép nối\"}");
        }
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
    private void addCORSHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }
}