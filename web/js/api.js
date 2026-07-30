// API Module - Xử lý HTTP API calls

const API = "http://localhost:8080/api";

// Lấy thông tin trận đấu
async function fetchMatchInfo() {
    if (!matchId) {
        const defaultWhite = { username: 'Người chơi trắng', rating: 1200 };
        const defaultBlack = { username: 'Người chơi đen', rating: 1200 };
        updatePlayerBars(defaultWhite, defaultBlack);
        return;
    }
    
    try {
        const response = await fetch(`${API}/game/match/${matchId}`, {
            headers: {
                "Authorization": "Bearer " + token
            }
        });
        
        if (response.ok) {
            const match = await response.json();
            if (match && match.whitePlayer && match.blackPlayer) {
                whitePlayer = match.whitePlayer.username || 'Người chơi trắng';
                blackPlayer = match.blackPlayer.username || 'Người chơi đen';
                
                // Xác định màu quân của người chơi hiện tại
                if (whitePlayer === username) {
                    currentPlayer = 'white';
                } else if (blackPlayer === username) {
                    currentPlayer = 'black';
                } else {
                    currentPlayer = 'spectator';
                }
                
                const whiteInfo = { username: whitePlayer, rating: match.whitePlayer.rating };
                const blackInfo = { username: blackPlayer, rating: match.blackPlayer.rating };
                updatePlayerBars(whiteInfo, blackInfo);

                const colorText = currentPlayer === "white" ? "Trắng" : currentPlayer === "black" ? "Đen" : "Khán giả";
                document.getElementById("yourColor").textContent = colorText;
                const yourColor2 = document.getElementById("yourColor2");
                if (yourColor2) yourColor2.textContent = colorText;
                
                if (board) {
                    board.orientation(currentPlayer === 'black' ? 'black' : 'white');
                }
            } else {
                const defaultWhite = { username: 'Người chơi trắng', rating: 1200 };
                const defaultBlack = { username: 'Người chơi đen', rating: 1200 };
                updatePlayerBars(defaultWhite, defaultBlack);
            }
        } else {
            const defaultWhite = { username: 'Người chơi trắng', rating: 1200 };
            const defaultBlack = { username: 'Người chơi đen', rating: 1200 };
            updatePlayerBars(defaultWhite, defaultBlack);
        }
    } catch (error) {
        console.error("Lỗi khi lấy thông tin trận đấu:", error);
        const defaultWhite = { username: 'Người chơi trắng', rating: 1200 };
        const defaultBlack = { username: 'Người chơi đen', rating: 1200 };
        updatePlayerBars(defaultWhite, defaultBlack);
    }
}

// Lưu nước đi vào database
async function saveMoveToDatabase(moveData) {
    try {
        await fetch(`${API}/game/move`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            body: JSON.stringify(moveData)
        });
    } catch (error) {
        // Error saving move
    }
}

// Lưu chat vào database
async function saveChatToDatabase(chatData) {
    try {
        await fetch(`${API}/game/chat`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            body: JSON.stringify(chatData)
        });
    } catch (error) {
        // Error saving chat
    }
}

// Gửi thông báo hết thời gian đến server
async function sendTimeoutToServer(loser, winner) {
    try {
        const timeoutData = {
            matchId: matchId,
            loser: loser,
            winner: winner
        };
        
        const response = await fetch(`${API}/game/timeout`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            body: JSON.stringify(timeoutData)
        });
        
        if (!response.ok) {
            console.error("Không thể gửi thông báo hết thời gian.");
        }
    } catch (error) {
        console.error("Lỗi khi gửi thông báo hết thời gian:", error);
    }
}

// Rời khỏi hàng đợi ghép đôi
async function leaveMatchmakingQueue() {
    try {
        await fetch(`${API}/matchmaking/leave`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            keepalive: true
        });
    } catch (error) {
        console.error("Lỗi khi hủy ghép:", error);
    }
}

// Rời khỏi trận đấu
async function leaveMatch() {
    try {
        await fetch(`${API}/game/leave`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            body: JSON.stringify({
                matchId: matchId,
                username: username
            }),
            keepalive: true
        });
    } catch (error) {
        console.error("Lỗi khi rời khỏi trận đấu:", error);
    }
}
