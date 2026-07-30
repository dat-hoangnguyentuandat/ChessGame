package chessgame.handler;

import chessgame.dto.ChatMessage;
import chessgame.dto.MoveMessage;
import chessgame.server.Server;
import com.google.gson.Gson;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// Xử lý kết nối và giao tiếp với mỗi client kết nối đến server
public class ClientHandler extends Thread {
    private Socket clientSocket;
    private BufferedReader in;
    private PrintWriter out;
    private String username;
    private Long matchId;
    private CopyOnWriteArrayList<ClientHandler> clients;
    private Gson gson = new Gson();
    private Server server;

    // Khởi tạo handler cho một client mới với socket và danh sách clients
    public ClientHandler(Socket socket, CopyOnWriteArrayList<ClientHandler> clients, Server server) {
        this.clientSocket = socket;
        this.clients = clients;
        this.server = server;
        try {
            in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            out = new PrintWriter(clientSocket.getOutputStream(), true);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Xử lý luồng giao tiếp chính với client
    @Override
    public void run() {
        try {
            String firstLine = in.readLine();
            if (firstLine != null && firstLine.startsWith("GET")) {
                handleWebSocketHandshake(firstLine);
                handleWebSocketMessages();
            } else {
                handleMessage(firstLine);
                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    handleMessage(inputLine);
                }
            }
        } catch (IOException e) {
            // Client disconnected
        } finally {
            closeConnection();
        }
    }

    // Xử lý quá trình bắt tay WebSocket khi client kết nối
    private void handleWebSocketHandshake(String firstLine) throws IOException {
        String line;
        String webSocketKey = null;
        while ((line = in.readLine()) != null && !line.isEmpty()) {
            if (line.startsWith("Sec-WebSocket-Key:")) {
                webSocketKey = line.substring("Sec-WebSocket-Key:".length()).trim();
            }
        }
        
        if (webSocketKey != null) {
            String acceptKey = generateWebSocketAcceptKey(webSocketKey);
            out.print("HTTP/1.1 101 Switching Protocols\r\n");
            out.print("Upgrade: websocket\r\n");
            out.print("Connection: Upgrade\r\n");
            out.print("Sec-WebSocket-Accept: " + acceptKey + "\r\n");
            out.print("\r\n");
            out.flush();
        }
    }

    // Tạo khóa chấp nhận WebSocket từ khóa yêu cầu
    private String generateWebSocketAcceptKey(String key) {
        try {
            String magic = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest((key + magic).getBytes("UTF-8"));
            return java.util.Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }

    // Xử lý các tin nhắn WebSocket từ client
    private void handleWebSocketMessages() throws IOException {
        try {
            while (true) {
                // Đọc WebSocket frame
                int b1 = clientSocket.getInputStream().read();
                if (b1 == -1) break;
                
                boolean fin = (b1 & 0x80) != 0;
                int opcode = b1 & 0x0F;
                
                // Opcode 8 = close
                if (opcode == 8) break;
                // Opcode 1 = text frame
                if (opcode != 1) continue;
                
                int b2 = clientSocket.getInputStream().read();
                if (b2 == -1) break;
                
                boolean masked = (b2 & 0x80) != 0;
                int payloadLength = b2 & 0x7F;
                
                if (payloadLength == 126) {
                    payloadLength = (clientSocket.getInputStream().read() << 8) | clientSocket.getInputStream().read();
                } else if (payloadLength == 127) {
                    // Skip extended payload length (not implemented)
                    for (int i = 0; i < 8; i++) clientSocket.getInputStream().read();
                    continue;
                }
                
                byte[] maskingKey = new byte[4];
                if (masked) {
                    clientSocket.getInputStream().read(maskingKey);
                }
                
                byte[] payload = new byte[payloadLength];
                clientSocket.getInputStream().read(payload);
                
                if (masked) {
                    for (int i = 0; i < payload.length; i++) {
                        payload[i] = (byte) (payload[i] ^ maskingKey[i % 4]);
                    }
                }
                
                String message = new String(payload, "UTF-8");
                handleMessage(message);
            }
        } catch (Exception e) {
            // WebSocket closed
        }
    }

    // Xử lý các loại tin nhắn khác nhau từ client dựa trên tiền tố
    private void handleMessage(String message) {
        try {
            if (message.startsWith("MOVE:")) {
                handleMoveMessage(message.substring(5));
            } else if (message.startsWith("CHAT:")) {
                handleChatMessage(message.substring(5));
            } else if (message.startsWith("JOIN:")) {
                handleJoinMessage(message.substring(5));
	    } else if (message.startsWith("LEAVE:")) {
                handleLeaveMessage(message.substring(6));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Xử lý tin nhắn di chuyển quân cờ từ client
    private void handleMoveMessage(String moveJson) {
        try {
            MoveMessage moveMsg = gson.fromJson(moveJson, MoveMessage.class);
            this.matchId = moveMsg.getMatchId();
            
            // Nếu game over, cập nhật database trước khi broadcast
            if (moveMsg.isGameOver()) {
                String matchIdStr = "match-" + moveMsg.getMatchId();
                String winner = moveMsg.getPlayer();
                
                // Tìm opponent
                String opponent = findOpponentFromServer(winner, moveMsg.getMatchId());
                
                if (opponent != null) {
                    // Cập nhật kết quả vào database
                    server.updateMatchResult(matchIdStr, moveMsg.getGameResult(), winner);
                }
            }
            
            broadcastToMatch("MOVE:" + moveJson, moveMsg.getMatchId(), moveMsg.getPlayer());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Xử lý tin nhắn chat từ client
    private void handleChatMessage(String chatJson) {
        try {
            ChatMessage chatMsg = gson.fromJson(chatJson, ChatMessage.class);
            // Broadcast đến tất cả client trong trận đấu, bao gồm cả người gửi
            broadcastToMatch("CHAT:" + chatJson, chatMsg.getMatchId(), null);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Xử lý yêu cầu tham gia trận đấu từ client
    private void handleJoinMessage(String joinInfo) {
        try {
            String[] parts = joinInfo.split(":");
            if (parts.length == 2) {
                this.username = parts[0];
                this.matchId = Long.parseLong(parts[1]);
                sendMessage("JOIN_OK:" + username + ":" + matchId);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Xử lý yêu cầu rời khỏi trận đấu từ client
    private void handleLeaveMessage(String leaveInfo) {
        try {
            String[] parts = leaveInfo.split(":");
            if (parts.length == 2) {
                String username = parts[0];
                Long matchId = Long.parseLong(parts[1]);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    // Gửi tin nhắn đến tất cả client trong cùng một trận đấu
    private void broadcastToMatch(String message, Long matchId) {
        broadcastToMatch(message, matchId, null);
    }

    // Gửi tin nhắn đến tất cả client trong cùng một trận đấu, có thể loại trừ một người dùng cụ thể
    private void broadcastToMatch(String message, Long matchId, String excludeUsername) {
        for (ClientHandler client : clients) {
            if (client.matchId != null && client.matchId.equals(matchId)) {
                if (excludeUsername == null || !excludeUsername.equals(client.username)) {
                    client.sendMessage(message);
                }
            }
        }
    }

    // Gửi tin nhắn đến client này thông qua WebSocket
    public void sendMessage(String message) {
        try {
            // Gửi WebSocket text frame
            byte[] payload = message.getBytes("UTF-8");
            int length = payload.length;
            
            // Frame header
            clientSocket.getOutputStream().write(0x81); // FIN + text frame
            
            if (length <= 125) {
                clientSocket.getOutputStream().write(length);
            } else if (length <= 65535) {
                clientSocket.getOutputStream().write(126);
                clientSocket.getOutputStream().write((length >> 8) & 0xFF);
                clientSocket.getOutputStream().write(length & 0xFF);
            }
            
            // Payload
            clientSocket.getOutputStream().write(payload);
            clientSocket.getOutputStream().flush();
        } catch (Exception e) {
            // Error sending message
        }
    }

    // Đóng kết nối với client và thực hiện dọn dẹp
    private void closeConnection() {
        try {
            if (username != null && matchId != null) {
                broadcastToMatch("LEAVE:" + username + ":" + matchId, matchId);
                String opponent = findOpponentFromServer(username, matchId);
                if (opponent != null) {
                    server.handlePlayerDisconnect("match-" + matchId.toString(), username, opponent);
                } else {
                    opponent = findOpponent(username, matchId);
                    if (opponent != null) {
                        server.handlePlayerDisconnect("match-" + matchId.toString(), username, opponent);
                    }
                }
            }
            if (in != null) in.close();
            if (out != null) out.close();
            if (clientSocket != null) clientSocket.close();
            clients.remove(this);
        } catch (IOException e) {
            // Error closing connection
        }
    }

    // Tìm đối thủ của người chơi từ server
    private String findOpponentFromServer(String username, Long matchId) {
        try {
            String matchIdStr = "match-" + matchId.toString();
            ConcurrentHashMap<String, String[]> activeMatches = server.getActiveMatches();
            String[] players = activeMatches.get(matchIdStr);
            if (players != null && players.length == 2) {
                if (players[0].equals(username)) {
                    return players[1];
                } else if (players[1].equals(username)) {
                    return players[0];
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    // Tìm đối thủ của người chơi từ danh sách client hiện tại
    private String findOpponent(String username, Long matchId) {
        for (ClientHandler client : clients) {
            if (client.matchId != null && client.matchId.equals(matchId) &&
                client.username != null && !client.username.equals(username)) {
                return client.username;
            }
        }
        return null;
    }

    // Lấy tên người dùng của client này
    public String getUsername() {
        return username;
    }

    // Lấy ID trận đấu mà client này đang tham gia
    public Long getMatchId() {
        return matchId;
    }
}