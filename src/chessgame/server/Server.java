package chessgame.server;

import chessgame.handler.ClientHandler;
import chessgame.handler.*;
import chessgame.model.DBAccess;
import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

// Class chính quản lý HTTP server và WebSocket server
public class Server {
    private static final int HTTP_PORT = 8080;
    private static final int SOCKET_PORT = 8081;
    private com.sun.net.httpserver.HttpServer httpServer;
    private ServerSocket serverSocket;
    private CopyOnWriteArrayList<ClientHandler> clients;
    private DBAccess dbAccess;
    private CopyOnWriteArrayList<String> matchmakingQueue = new CopyOnWriteArrayList<>();
    private ConcurrentHashMap<String, String[]> activeMatches = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, String> tokenToUser = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, String> userToMatch = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, CopyOnWriteArrayList<String>> matchMoves = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, Boolean> gameOverMatches = new ConcurrentHashMap<>(); // Track matches đã game over

    // Khởi tạo server
    public Server() {
        clients = new CopyOnWriteArrayList<>();
        dbAccess = new DBAccess();
    }

    // Khởi động server
    public void start() {
        try {
            System.out.println("=================================");
            System.out.println("Starting Chess Game Server...");
            System.out.println("=================================");
            startHttpServer();
            startSocketServer();
            System.out.println("=================================");
            System.out.println("Server started successfully!");
            System.out.println("HTTP Server: http://localhost:" + HTTP_PORT);
            System.out.println("WebSocket Server: ws://localhost:" + SOCKET_PORT);
            System.out.println("=================================");
        } catch (IOException e) {
            System.err.println("Failed to start server:");
            e.printStackTrace();
        }
    }

    // Khởi động HTTP server
    private void startHttpServer() throws IOException {
        httpServer = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress(HTTP_PORT), 0);
        httpServer.createContext("/", new StaticFileHandler());
        httpServer.createContext("/api/users/register", new RegisterHandler(dbAccess));
        httpServer.createContext("/api/users/login", new LoginHandler(dbAccess, tokenToUser));
        httpServer.createContext("/api/users/", new UserHandler(dbAccess));
        MatchmakingHandler matchmakingHandler = new MatchmakingHandler(this, matchmakingQueue, activeMatches, tokenToUser, userToMatch);
        httpServer.createContext("/api/matchmaking/join", matchmakingHandler);
        httpServer.createContext("/api/matchmaking/leave", matchmakingHandler);
        httpServer.createContext("/api/matchmaking/status", matchmakingHandler);
        GameHandler gameHandler = new GameHandler(this);
        httpServer.createContext("/api/game/match/", gameHandler);
        httpServer.createContext("/api/game/move", gameHandler);
        httpServer.createContext("/api/game/chat", gameHandler);
        httpServer.createContext("/api/game/timeout", gameHandler);
        httpServer.createContext("/api/game/messages/", gameHandler);
        httpServer.createContext("/api/game/leave", gameHandler);
        httpServer.createContext("/api/game/history", gameHandler);
        httpServer.createContext("/api/game/replay/", gameHandler);
        httpServer.setExecutor(Executors.newFixedThreadPool(10));
        httpServer.start();
        System.out.println("✓ HTTP Server listening on port " + HTTP_PORT);
    }

    // Khởi động WebSocket server
    private void startSocketServer() throws IOException {
        serverSocket = new ServerSocket(SOCKET_PORT);
        System.out.println("✓ WebSocket Server listening on port " + SOCKET_PORT);
        new Thread(() -> {
            try {
                while (true) {
                    Socket clientSocket = serverSocket.accept();
                    ClientHandler clientHandler = new ClientHandler(clientSocket, clients, this);
                    clients.add(clientHandler);
                    clientHandler.start();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    // Dừng server
    public void stop() {
        try {
            if (httpServer != null) {
                httpServer.stop(0);
            }
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Cập nhật Elo rating sau khi kết thúc trận
    public void updateEloRatings(String matchId, String gameResult) {
        try {
            String[] players = activeMatches.get(matchId);
            if (players == null || players.length < 2) {
                players = getPlayersFromDatabase(matchId);
                if (players == null || players.length < 2) return;
            }
            String whitePlayer = players[0];
            String blackPlayer = players[1];
            int whiteRating = getUserRating(whitePlayer);
            int blackRating = getUserRating(blackPlayer);
            double[] newRatings = calculateEloChange(whiteRating, blackRating, gameResult);
            updateUserRating(whitePlayer, (int) Math.round(newRatings[0]));
            updateUserRating(blackPlayer, (int) Math.round(newRatings[1]));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Lấy rating của người chơi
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

    // Cập nhật rating mới cho người chơi
    private void updateUserRating(String username, int newRating) {
        try {
            String sql = "UPDATE users SET rating = ? WHERE username = ?";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setInt(1, newRating);
            stmt.setString(2, username);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Tính toán thay đổi Elo rating
    private double[] calculateEloChange(int whiteRating, int blackRating, String gameResult) {
        int K = 32;
        double expectedWhite = 1.0 / (1 + Math.pow(10, (blackRating - whiteRating) / 400.0));
        double expectedBlack = 1.0 / (1 + Math.pow(10, (whiteRating - blackRating) / 400.0));
        double actualWhite = 0.5, actualBlack = 0.5;
        
        if ("WHITE_WIN".equals(gameResult)) {
            actualWhite = 1.0;
            actualBlack = 0.0;
        } else if ("BLACK_WIN".equals(gameResult)) {
            actualWhite = 0.0;
            actualBlack = 1.0;
        } else if ("DRAW".equals(gameResult)) {
            actualWhite = 0.5;
            actualBlack = 0.5;
        }
        
        int newWhiteRating = (int) Math.round(whiteRating + K * (actualWhite - expectedWhite));
        int newBlackRating = (int) Math.round(blackRating + K * (actualBlack - expectedBlack));
        return new double[]{Math.max(100, newWhiteRating), Math.max(100, newBlackRating)};
    }

    // Xử lý khi người chơi timeout
    public void handlePlayerDisconnect(String matchId, String loser, String winner) {
        // Kiểm tra xem match đã game over chưa
        if (gameOverMatches.containsKey(matchId) && gameOverMatches.get(matchId)) {
            return;
        }
        
        try {
            String[] players = activeMatches.get(matchId);
            boolean matchExisted = activeMatches.containsKey(matchId);
            boolean userExisted = userToMatch.containsKey(loser);
            
            if (!matchExisted) {
                players = getPlayersFromDatabase(matchId);
                if (players != null && players.length == 2) {
                    activeMatches.put(matchId, players);
                } else return;
            } else {
                players = activeMatches.get(matchId);
            }
            
            if (players != null && players.length == 2) {
                // Nếu winner không được chỉ định rõ ràng, xác định người thắng là người còn lại
                if (winner == null || winner.isEmpty()) {
                    if (players[0].equals(loser)) {
                        winner = players[1];
                    } else if (players[1].equals(loser)) {
                        winner = players[0];
                    }
                }
                
                // Kiểm tra tính hợp lệ của winner
                if (!players[0].equals(winner) && !players[1].equals(winner)) {
                    if (players[0].equals(loser)) winner = players[1];
                    else if (players[1].equals(loser)) winner = players[0];
                    else {
                        if (!matchExisted) activeMatches.remove(matchId);
                        if (!userExisted) userToMatch.remove(loser);
                        return;
                    }
                }
            }
            
            if (!userToMatch.containsKey(loser)) {
                userToMatch.put(loser, matchId);
            }
            
            String timeoutMessage = "{\"type\":\"TIMEOUT\",\"data\":{\"matchId\":\"" + matchId + 
                    "\",\"loser\":\"" + loser + "\",\"winner\":\"" + winner + 
                    "\",\"timestamp\":\"" + System.currentTimeMillis() + "\"}}";
            matchMoves.computeIfAbsent(matchId, k -> new CopyOnWriteArrayList<>()).add(timeoutMessage);
            
            // Xác định kết quả dựa vào người thắng
            String whitePlayer = players[0];
            String finalResult = winner.equals(whitePlayer) ? "WHITE_WIN" : "BLACK_WIN";
            
            updateMatchResult(matchId, "win", winner);
            updateEloRatings(matchId, finalResult);
            
            if (!matchExisted) activeMatches.remove(matchId);
            if (!userExisted) userToMatch.remove(loser);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Cập nhật kết quả trận đấu vào database
    public void updateMatchResult(String matchId, String gameResult, String winningPlayer) {
        try {
            String matchIdNumber = matchId.replace("match-", "");
            int matchDbId;
            try {
                matchDbId = Integer.parseInt(matchIdNumber);
            } catch (NumberFormatException e) {
                return;
            }
            
            String[] players = activeMatches.get(matchId);
            if (players == null || players.length < 2) {
                players = getPlayersFromDatabase(matchId);
                if (players == null || players.length < 2) {
                    return;
                }
            }
            
            String whitePlayer = players[0];
            String blackPlayer = players[1];
            String result;
            
            switch (gameResult) {
                case "win":
                    // winningPlayer là người chiến thắng thực sự
                    result = winningPlayer.equals(whitePlayer) ? "WHITE_WIN" : 
                            winningPlayer.equals(blackPlayer) ? "BLACK_WIN" : "DRAW";
                    break;
                case "lose":
                    // winningPlayer là người thua -> người kia thắng
                    result = winningPlayer.equals(whitePlayer) ? "BLACK_WIN" : 
                            winningPlayer.equals(blackPlayer) ? "WHITE_WIN" : "DRAW";
                    break;
                case "draw":
                    result = "DRAW";
                    break;
                default:
                    result = "DRAW";
                    break;
            }
            
            String sql = "UPDATE matches SET result = ?, ended_at = NOW() WHERE id = ?";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setString(1, result);
            stmt.setInt(2, matchDbId);
            stmt.executeUpdate();
            
            // Đánh dấu match đã game over trong memory
            gameOverMatches.put(matchId, true);
            
            // Cập nhật Elo ratings
            updateEloRatings(matchId, result);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Lấy thông tin người chơi từ database
    private String[] getPlayersFromDatabase(String matchId) {
        try {
            String matchIdNumber = matchId.replace("match-", "");
            int matchDbId;
            try {
                matchDbId = Integer.parseInt(matchIdNumber);
            } catch (NumberFormatException e) {
                return null;
            }
            
            String sql = "SELECT u1.username as white_player, u2.username as black_player " +
                        "FROM matches m " +
                        "JOIN users u1 ON m.white_player_id = u1.id " +
                        "JOIN users u2 ON m.black_player_id = u2.id " +
                        "WHERE m.id = ?";
            
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setInt(1, matchDbId);
            ResultSet rs = stmt.executeQuery();
            
            if (rs.next()) {
                return new String[]{rs.getString("white_player"), rs.getString("black_player")};
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    // Tạo trận đấu mới trong database
    public int createMatchInDatabase(String whitePlayer, String blackPlayer) {
        try {
            int whitePlayerId = getUserId(whitePlayer);
            int blackPlayerId = getUserId(blackPlayer);
            String sql = "INSERT INTO matches (white_player_id, black_player_id, result) VALUES (?, ?, ?)";
            PreparedStatement stmt = dbAccess.prepare(sql, Statement.RETURN_GENERATED_KEYS);
            stmt.setInt(1, whitePlayerId);
            stmt.setInt(2, blackPlayerId);
            stmt.setString(3, "IN_PROGRESS");
            int result = stmt.executeUpdate();
            if (result > 0) {
                ResultSet rs = stmt.getGeneratedKeys();
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    // Lấy ID của người dùng
    private int getUserId(String username) {
        try {
            String sql = "SELECT id FROM users WHERE username = ?";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("id");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    // Lưu nước đi vào database
    public void saveMoveToDatabase(String matchId, String player, String san, String fen) {
        try {
            String matchIdNumber = matchId.replace("match-", "");
            int matchDbId;
            try {
                matchDbId = Integer.parseInt(matchIdNumber);
            } catch (NumberFormatException e) {
                return;
            }
            int playerId = getUserId(player);
            String sql = "INSERT INTO moves (match_id, player_id, san, fen) VALUES (?, ?, ?, ?)";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setInt(1, matchDbId);
            stmt.setInt(2, playerId);
            stmt.setString(3, san);
            stmt.setString(4, fen);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Lưu tin nhắn chat vào database
    public void saveChatToDatabase(String matchId, String username, String message) {
        try {
            String matchIdNumber = matchId.replace("match-", "");
            int matchDbId;
            try {
                matchDbId = Integer.parseInt(matchIdNumber);
            } catch (NumberFormatException e) {
                return;
            }
            int senderId = getUserId(username);
            String sql = "INSERT INTO chat_messages (match_id, sender_id, content) VALUES (?, ?, ?)";
            PreparedStatement stmt = dbAccess.prepare(sql);
            stmt.setInt(1, matchDbId);
            stmt.setInt(2, senderId);
            stmt.setString(3, message);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    // Broadcast message tới tất cả client trong trận
    public void broadcastToMatch(String message, String matchId) {
        long matchIdLong = Long.parseLong(matchId.replace("match-", ""));
        for (ClientHandler client : clients) {
            if (client.getMatchId() != null && client.getMatchId().equals(matchIdLong)) {
                client.sendMessage(message);
            }
        }
    }

    // Getters
    public DBAccess getDbAccess() {
        return dbAccess;
    }

    public ConcurrentHashMap<String, String[]> getActiveMatches() {
        return activeMatches;
    }

    public ConcurrentHashMap<String, String> getUserToMatch() {
        return userToMatch;
    }

    public ConcurrentHashMap<String, CopyOnWriteArrayList<String>> getMatchMoves() {
        return matchMoves;
    }

    public ConcurrentHashMap<String, Boolean> getGameOverMatches() {
        return gameOverMatches;
    }

    public ConcurrentHashMap<String, String> getTokenToUser() {
        return tokenToUser;
    }

    public CopyOnWriteArrayList<String> getMatchmakingQueue() {
        return matchmakingQueue;
    }

    public static void main(String[] args) {
        Server server = new Server();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
    }
}