package chessgame.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import chessgame.model.DBAccess;
import chessgame.security.PasswordUtil;
import java.io.*;
import java.sql.*;
import java.util.concurrent.ConcurrentHashMap;

// Xử lý yêu cầu đăng nhập của người dùng và tạo token xác thực
public class LoginHandler implements HttpHandler {
    private DBAccess dbAccess;
    private ConcurrentHashMap<String, String> tokenToUser;

    // Khởi tạo handler xử lý đăng nhập với kết nối database và map token
    public LoginHandler(DBAccess dbAccess, ConcurrentHashMap<String, String> tokenToUser) {
        this.dbAccess = dbAccess;
        this.tokenToUser = tokenToUser;
    }

    // Xử lý yêu cầu HTTP đăng nhập từ client
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        
        if ("POST".equals(exchange.getRequestMethod())) {
            try {
                InputStream is = exchange.getRequestBody();
                String requestBody = new String(is.readAllBytes());
                String username = "";
                String password = "";
                
                String[] parts = requestBody.replace("{", "").replace("}", "").replace("\"", "").split(",");
                for (String part : parts) {
                    String[] keyValue = part.split(":");
                    if (keyValue.length == 2) {
                        if (keyValue[0].trim().equals("username")) {
                            username = keyValue[1].trim();
                        } else if (keyValue[0].trim().equals("password")) {
                            password = keyValue[1].trim();
                        }
                    }
                }
                
                if (username.isEmpty() || password.isEmpty()) {
                    sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"Tên đăng nhập và mật khẩu không được để trống\"}");
                    return;
                }
                
                String sql = "SELECT id, username, password, rating FROM users WHERE username = ?";
                PreparedStatement stmt = dbAccess.prepare(sql);
                stmt.setString(1, username);
                ResultSet rs = stmt.executeQuery();
                
                if (rs.next() && PasswordUtil.verifyPassword(password, rs.getString("password"))) {
                    int userId = rs.getInt("id");
                    String userName = rs.getString("username");
                    int rating = rs.getInt("rating");
                    String token = "fake-jwt-token-" + userId;
                    tokenToUser.put(token, userName);
                    
                    String response = "{"
                            + "\"token\":\"" + token + "\","
                            + "\"username\":\"" + userName + "\","
                            + "\"rating\":" + rating
                            + "}";
                    sendResponse(exchange, 200, response);
                } else {
                    sendResponse(exchange, 401, "{\"status\":\"error\",\"message\":\"Sai tài khoản hoặc mật khẩu\"}");
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi đăng nhập: " + e.getMessage() + "\"}");
            }
        } else {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(405, -1);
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