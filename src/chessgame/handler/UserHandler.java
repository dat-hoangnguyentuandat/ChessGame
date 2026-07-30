package chessgame.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import chessgame.model.DBAccess;
import java.io.*;
import java.sql.*;

// Xử lý các yêu cầu liên quan đến thông tin người dùng
public class UserHandler implements HttpHandler {
    private DBAccess dbAccess;

    // Khởi tạo handler xử lý thông tin người dùng với kết nối database
    public UserHandler(DBAccess dbAccess) {
        this.dbAccess = dbAccess;
    }

    // Xử lý yêu cầu HTTP để lấy thông tin chi tiết của một người dùng
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equals(exchange.getRequestMethod())) {
            addCORSHeaders(exchange);
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        
        if ("GET".equals(exchange.getRequestMethod())) {
            try {
                String path = exchange.getRequestURI().getPath();
                String username = path.substring(path.lastIndexOf("/") + 1);
                
                String sql = "SELECT id, username, rating FROM users WHERE username = ?";
                PreparedStatement stmt = dbAccess.prepare(sql);
                stmt.setString(1, username);
                ResultSet rs = stmt.executeQuery();
                
                if (rs.next()) {
                    int userId = rs.getInt("id");
                    String userName = rs.getString("username");
                    int rating = rs.getInt("rating");
                    
                    String response = "{"
                            + "\"id\":" + userId + ","
                            + "\"username\":\"" + userName + "\","
                            + "\"rating\":" + rating
                            + "}";
                    sendResponse(exchange, 200, response);
                } else {
                    sendResponse(exchange, 404, "{\"status\":\"error\",\"message\":\"Không tìm thấy người dùng\"}");
                }
            } catch (Exception e) {
                e.printStackTrace();
                sendResponse(exchange, 500, "{\"status\":\"error\",\"message\":\"Lỗi khi lấy thông tin người dùng: " + e.getMessage() + "\"}");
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