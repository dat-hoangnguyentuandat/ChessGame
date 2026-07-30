package chessgame.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import chessgame.model.DBAccess;
import chessgame.security.PasswordUtil;
import java.io.*;
import java.sql.*;

// Xử lý yêu cầu đăng ký tài khoản mới từ người dùng
public class RegisterHandler implements HttpHandler {
    private DBAccess dbAccess;

    // Khởi tạo handler xử lý đăng ký với kết nối database
    public RegisterHandler(DBAccess dbAccess) {
        this.dbAccess = dbAccess;
    }

    // Xử lý yêu cầu HTTP đăng ký tài khoản từ client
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
                
                String checkSql = "SELECT COUNT(*) FROM users WHERE username = ?";
                PreparedStatement checkStmt = dbAccess.prepare(checkSql);
                checkStmt.setString(1, username);
                ResultSet rs = checkStmt.executeQuery();
                rs.next();
                int count = rs.getInt(1);
                
                if (count > 0) {
                    sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"Tên đăng nhập đã tồn tại\"}");
                    return;
                }
                
                String hashedPassword = PasswordUtil.hashPassword(password);
                String insertSql = "INSERT INTO users (username, password, rating) VALUES (?, ?, 1200)";
                PreparedStatement insertStmt = dbAccess.prepare(insertSql);
                insertStmt.setString(1, username);
                insertStmt.setString(2, hashedPassword);
                int result = insertStmt.executeUpdate();
                
                if (result > 0) {
                    sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Đăng ký thành công\"}");
                } else {
                    sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi đăng ký\"}");
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi đăng ký: " + e.getMessage() + "\"}");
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