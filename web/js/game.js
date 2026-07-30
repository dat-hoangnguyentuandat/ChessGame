// Biến toàn cục
let matchId = null;
let username = null;
let token = null;
let game = null;
let board = null;
let currentPlayer = 'white';
let whitePlayer = 'Người chơi trắng';
let blackPlayer = 'Người chơi đen';
let gameOverMessage = "";

// Khởi tạo khi trang được tải
window.onload = async function() {
    // Kiểm tra nếu các thư viện cần thiết đã được tải
    if (typeof Chess === 'undefined') {
        alert("Không thể tải thư viện Chess.js. Vui lòng làm mới trang.");
        return;
    }
    
    if (typeof Chessboard === 'undefined') {
        alert("Không thể tải thư viện Chessboard.js. Vui lòng làm mới trang.");
        return;
    }
    
    // Lấy các tham số từ URL
    const urlParams = new URLSearchParams(window.location.search);
    matchId = urlParams.get("matchId");
    
    // Lấy token và thông tin người dùng từ localStorage
    token = localStorage.getItem("token");
    const userJson = localStorage.getItem("user");
    
    if (userJson) {
        const userObj = JSON.parse(userJson);
        username = userObj.username;
    }
    
    // Kiểm tra nếu không có matchId hoặc token
    if (!matchId || !token) {
        alert("Thông tin trận đấu không hợp lệ!");
        window.location.href = "lobby.html";
        return;
    }
    
    // Lấy thông tin trận đấu để xác định màu quân của người chơi
    await fetchMatchInfo();
    
    // Khởi tạo trạng thái trò chơi
    game = new Chess();
    
    // Khởi tạo bàn cờ với hướng đúng
    initBoard();
    
    // Kết nối WebSocket để nhận real-time updates
    connectWebSocket();
};

// Xử lý khi cửa sổ đóng hoặc chuyển trang
window.addEventListener('beforeunload', function(event) {
    stopTimer();
    
    if (matchId && token) {
        leaveMatch();
    }
    
    leaveMatchmakingQueue();
});

// Xử lý Enter key cho chat input
document.addEventListener('DOMContentLoaded', function() {
    const chatInput = document.getElementById("chatInput");
    if (chatInput) {
        chatInput.addEventListener('keydown', function(e) {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                sendChat();
            }
        });
    }
});
