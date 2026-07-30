// WebSocket Module - Xử lý kết nối và messages WebSocket

const SOCKET_URL = "ws://localhost:8081";
let socket = null;
let isWebSocketReady = false;

// Kết nối WebSocket
function connectWebSocket() {
    try {
        isWebSocketReady = false;
        socket = new WebSocket(SOCKET_URL);
        
        socket.onopen = function() {
            isWebSocketReady = true;
            const matchIdNumber = matchId.replace("match-", "");
            socket.send(`JOIN:${username}:${matchIdNumber}`);
            
            if (board) {
                board.destroy();
                initBoard(true);
            }
        };
        
        socket.onmessage = function(event) {
            handleWebSocketMessage(event.data);
        };
        
        socket.onerror = function(error) {
            // WebSocket error
        };
        
        socket.onclose = function() {
            isWebSocketReady = false;
            
            // Disable board khi mất kết nối
            if (board) {
                board.draggable = false;
            }
            
            // Thử kết nối lại sau 3 giây
            setTimeout(connectWebSocket, 3000);
        };
    } catch (error) {
        // Error connecting WebSocket
    }
}

// Xử lý message từ WebSocket
function handleWebSocketMessage(message) {
    if (message.startsWith("MOVE:")) {
        const moveJson = message.substring(5);
        try {
            const moveData = JSON.parse(moveJson);
            handleMoveMessageFromWebSocket(moveData);
        } catch (error) {
            // Error parsing move
        }
    } else if (message.startsWith("CHAT:")) {
        const chatJson = message.substring(5);
        try {
            const chatData = JSON.parse(chatJson);
            handleChatMessageFromWebSocket(chatData);
        } catch (error) {
            // Error parsing chat
        }
    } else if (message.startsWith("GAME_OVER:")) {
        const gameOverJson = message.substring(10);
        try {
            const gameOverData = JSON.parse(gameOverJson);
            handleGameOverMessage(gameOverData);
        } catch (error) {
            // Error parsing game over
        }
    } else if (message.startsWith("LEAVE:")) {
        const leaveInfo = message.substring(6);
        const parts = leaveInfo.split(":");
        if (parts.length >= 1) {
            const leavingUser = parts[0];
            const sysMsg = document.createElement('div');
            sysMsg.innerHTML = `<b><i class="fas fa-sign-out-alt"></i> Hệ thống:</b> ${leavingUser} đã rời trận đấu`;
            sysMsg.style.color = '#e74c3c';
            document.getElementById("chatBox").appendChild(sysMsg);
            scrollToBottom("chatBox");
        }
    }
}

// Xử lý message MOVE từ WebSocket
function handleMoveMessageFromWebSocket(moveData) {
    // Chỉ xử lý nếu không phải nước đi của chính mình
    if (moveData.player === username) {
        return;
    }
    
    try {
        // Thực hiện nước đi trên board
        const move = game.move({
            from: moveData.from || moveData.san.substring(0, 2),
            to: moveData.to || moveData.san.substring(2, 4),
            promotion: moveData.promotion || 'q'
        });
        
        if (!move) {
            // Nếu không thể parse từ from/to, thử dùng SAN
            game.move(moveData.san);
        }
        
        // Cập nhật board
        if (board) {
            board.position(game.fen());
        }
        
        // Cập nhật lượt đi
        updateTurnIndicator();
        
        // Dừng bộ đếm thời gian
        stopTimer();
        
        // Bắt đầu bộ đếm thời gian cho người chơi tiếp theo
        if (game && game.history().length > 0) {
            startTimer();
        }
        
        // Thêm vào moves box
        addMoveToBox(moveData.san, moveData.player);
        
        // Kiểm tra game over
        if (moveData.gameOver && moveData.gameOverMessage) {
            let gameResult = "draw";
            if (moveData.gameResult === "win") {
                gameResult = "lose";
            }
            gameOverMessage = moveData.gameOverMessage;
            showGameOverModal(moveData.gameOverMessage, gameResult);
            if (board) {
                board.draggable = false;
            }
            stopTimer();
        } else if (game.game_over()) {
            handleGameOver();
        }
    } catch (error) {
        // Error handling move
    }
}

// Xử lý message CHAT từ WebSocket
function handleChatMessageFromWebSocket(chatData) {
    const chatMsg = document.createElement('div');
    chatMsg.innerHTML = `<b><i class="fas fa-comment"></i> ${chatData.username}:</b> ${chatData.message}`;
    document.getElementById("chatBox").appendChild(chatMsg);
    scrollToBottom("chatBox");
}

// Xử lý message GAME_OVER từ WebSocket (timeout/leave)
function handleGameOverMessage(gameOverData) {
    // Nếu game đã kết thúc rồi, không hiển thị modal nữa
    if (gameOverMessage) {
        return;
    }
    
    const isWinner = gameOverData.winner === username;
    const result = isWinner ? "win" : "lose";
    gameOverMessage = gameOverData.message;
    showGameOverModal(gameOverData.message, result);
}

// Gửi nước đi qua WebSocket
async function sendMoveToServer(move, gameResult, gameOverMessage) {
    try {
        // Kiểm tra WebSocket trước
        if (!socket || socket.readyState !== WebSocket.OPEN || !isWebSocketReady) {
            alert("Chưa kết nối WebSocket!\n\nVui lòng đợi thông báo 'Sẵn sàng chơi!' trước khi di chuyển.\n\nNếu đã lâu, hãy làm mới trang.");
            game.undo();
            if (board) {
                board.position(game.fen());
            }
            return;
        }
        
        // Tạo move data
        const matchIdNumber = matchId.replace("match-", "");
        const moveData = {
            matchId: parseInt(matchIdNumber),
            san: move.san,
            fen: game.fen(),
            player: username,
            from: move.from,
            to: move.to,
            promotion: move.promotion
        };
        
        if (gameOverMessage) {
            moveData.gameOver = true;
            moveData.gameOverMessage = gameOverMessage;
            moveData.gameResult = gameResult; // "win", "lose", hoặc "draw"
        }
        
        // Gửi qua WebSocket
        socket.send(`MOVE:${JSON.stringify(moveData)}`);
        
        // Thêm nước đi vào moves box cho chính mình
        addMoveToBox(move.san, username);
        
        // Lưu vào database qua HTTP (không cần chờ response)
        saveMoveToDatabase(moveData);
        
    } catch (error) {
        console.error("Lỗi khi gửi nước đi:", error);
        alert("Lỗi kết nối khi gửi nước đi: " + error.message);
        game.undo();
        if (board) {
            board.position(game.fen());
        }
    }
}

// Gửi tin nhắn chat qua WebSocket
async function sendChat() {
    const input = document.getElementById("chatInput");
    if (!input || !matchId || !username) {
        return;
    }
    
    if (input.value.trim() !== "") {
        try {
            const matchIdNumber = matchId.replace("match-", "");
            const chatData = {
                matchId: parseInt(matchIdNumber),
                username: username,
                message: input.value.trim()
            };
            
            // Gửi qua WebSocket
            if (socket && socket.readyState === WebSocket.OPEN) {
                socket.send(`CHAT:${JSON.stringify(chatData)}`);
                
                // Xóa ô nhập
                input.value = '';
                
                // Lưu vào database qua HTTP (background)
                saveChatToDatabase(chatData);
            } else {
                alert("Chưa kết nối WebSocket!");
            }
        } catch (error) {
            alert("Lỗi khi gửi tin nhắn chat.");
        }
    }
}
