// Quản lý logic ghép nối và hiển thị sảnh chờ cho người chơi
let matchmakingInterval = null;
// Địa chỉ API cơ bản của ứng dụng
const API = "http://localhost:8080/api";
// Biến để lưu ID của trận đấu hiện tại
let currentMatchId = null;

// Biến để lưu thời gian bắt đầu tìm trận
let matchmakingStartTime = null;

// Biến để lưu interval cập nhật thời gian chờ
let waitTimeInterval = null;

// Tham gia hàng đợi ghép nối để tìm đối thủ
async function joinMatchmaking() {
    // Show loading state on buttons
    const findMatchBtn = document.querySelector('.btn-primary');
    const leaveBtn = document.querySelector('.btn-secondary');
    const originalText = findMatchBtn.innerHTML;
    findMatchBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Đang tìm đối thủ...';
    findMatchBtn.disabled = true;
    leaveBtn.disabled = false; // Enable nút Hủy tìm kiếm
    
    // Hiển thị thông báo đang tìm đối thủ
    document.getElementById("status").innerHTML = '<i class="fas fa-spinner fa-spin"></i> Đang tìm đối thủ...';
    
    // Lưu thời gian bắt đầu tìm trận
    matchmakingStartTime = new Date();
    
    // Bắt đầu cập nhật thời gian chờ
    if (waitTimeInterval) {
        clearInterval(waitTimeInterval);
    }
    waitTimeInterval = setInterval(updateWaitTime, 1000);
    
    try {
        // Gửi yêu cầu POST đến endpoint ghép nối
        const response = await fetch(`${API}/matchmaking/join`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + localStorage.getItem("token")
            }
        });
        
        if (response.ok) {
            const data = await response.json();
            handleMatchmakingResponse(data);
        } else {
            document.getElementById("status").innerHTML = '<i class="fas fa-exclamation-triangle"></i> Lỗi khi tham gia tìm đối thủ';
            clearInterval(waitTimeInterval);
            
            // Restore button state
            findMatchBtn.innerHTML = originalText;
            findMatchBtn.disabled = false;
        }
    } catch (error) {
        console.error("Error joining matchmaking:", error);
        document.getElementById("status").innerHTML = '<i class="fas fa-exclamation-triangle"></i> Lỗi kết nối';
        clearInterval(waitTimeInterval);
        
        // Restore button state
        findMatchBtn.innerHTML = originalText;
        findMatchBtn.disabled = false;
    }
}

// Cập nhật thời gian chờ khi đang tìm trận
function updateWaitTime() {
    if (!matchmakingStartTime) return;
    
    const now = new Date();
    const waitTimeInSeconds = Math.floor((now - matchmakingStartTime) / 1000);
    const minutes = Math.floor(waitTimeInSeconds / 60);
    const seconds = waitTimeInSeconds % 60;
    
    const waitTimeStr = `${minutes}:${seconds < 10 ? '0' + seconds : seconds}`;
    document.getElementById("waitTime").innerHTML = `<i class="fas fa-clock"></i> Thời gian chờ: ${waitTimeStr}`;
}

// Xử lý phản hồi từ server khi ghép nối
function handleMatchmakingResponse(data) {
    if (data.status === "MATCH_FOUND") {
        // Dừng cập nhật thời gian chờ
        if (waitTimeInterval) {
            clearInterval(waitTimeInterval);
        }
        
        // Dừng kiểm tra tìm trận đấu
        if (matchmakingInterval) {
            clearInterval(matchmakingInterval);
        }
        
        currentMatchId = data.matchId;
        
        let matchFoundMessage = `<i class="fas fa-check-circle"></i> Tìm thấy đối thủ: <b>${data.opponent}</b>`;
        matchFoundMessage += "<br>Đang chuyển sang trận đấu...";
        
        document.getElementById("status").innerHTML = matchFoundMessage;
        
        setTimeout(() => {
            location.href = `game.html?matchId=${data.matchId}`;
        }, 2000);
    } else if (data.status === "WAITING") {
        document.getElementById("status").innerHTML = '<i class="fas fa-search"></i> Đang tìm đối thủ... Vui lòng chờ';
        
        // Enable nút Hủy tìm kiếm và disable nút Tìm đối thủ
        const findMatchBtn = document.querySelector('.btn-primary');
        const leaveBtn = document.querySelector('.btn-secondary');
        
        findMatchBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Đang tìm...';
        findMatchBtn.disabled = true;
        leaveBtn.disabled = false;
        
        if (!matchmakingInterval) {
            matchmakingInterval = setInterval(checkMatchmakingStatus, 3000);
        }
    } else if (data.status === "ERROR") {
        document.getElementById("status").innerHTML = `<i class="fas fa-exclamation-triangle"></i> Lỗi: ${data.message}`;
        clearInterval(waitTimeInterval);
        
        // Restore button state
        const findMatchBtn = document.querySelector('.btn-primary');
        findMatchBtn.innerHTML = '<i class="fas fa-search"></i> Tìm đối thủ';
        findMatchBtn.disabled = false;
    }
}

// Rời khỏi hàng đợi ghép nối
async function leaveMatchmaking() {
    // Show loading state on buttons
    const leaveBtn = document.querySelector('.btn-secondary');
    const findMatchBtn = document.querySelector('.btn-primary');
    const originalText = leaveBtn.innerHTML;
    leaveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Đang hủy...';
    leaveBtn.disabled = true;
    
    try {
        const response = await fetch(`${API}/matchmaking/leave`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + localStorage.getItem("token")
            }
        });
        
        if (response.ok) {
            const data = await response.json();
            if (data.status === "LEFT_QUEUE") {
                document.getElementById("status").innerHTML = '<i class="fas fa-check-circle"></i> Đã rời hàng chờ';
                
                // Dừng cập nhật thời gian chờ
                if (waitTimeInterval) {
                    clearInterval(waitTimeInterval);
                    waitTimeInterval = null;
                }
                
                // Dừng interval kiểm tra ghép nối
                if (matchmakingInterval) {
                    clearInterval(matchmakingInterval);
                    matchmakingInterval = null;
                }
                
                // Reset thời gian chờ
                matchmakingStartTime = null;
                document.getElementById("waitTime").innerHTML = "";
                
                // Restore button states
                findMatchBtn.innerHTML = '<i class="fas fa-search"></i> Tìm đối thủ';
                findMatchBtn.disabled = false;
                
                // Disable nút Hủy tìm kiếm và restore text
                leaveBtn.innerHTML = originalText;
                leaveBtn.disabled = true;
            } else {
                // Trường hợp status không phải LEFT_QUEUE
                leaveBtn.innerHTML = originalText;
                leaveBtn.disabled = false;
            }
        } else {
            // Trường hợp response không ok
            leaveBtn.innerHTML = originalText;
            leaveBtn.disabled = false;
            alert("Không thể hủy tìm kiếm");
        }
    } catch (error) {
        console.error("Error leaving matchmaking:", error);
        alert("Lỗi kết nối khi hủy tìm kiếm.");
        // Restore button state
        leaveBtn.innerHTML = originalText;
        leaveBtn.disabled = false;
    }
}

// Kiểm tra trạng thái ghép nối định kỳ
async function checkMatchmakingStatus() {
    try {
        // Gửi yêu cầu POST đến endpoint ghép nối
        const response = await fetch(`${API}/matchmaking/join`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + localStorage.getItem("token")
            }
        });
        
        // Kiểm tra nếu yêu cầu thành công
        if (response.ok) {
            // Phân tích JSON response
            const data = await response.json();
            // Xử lý response từ server
            handleMatchmakingResponse(data);
        }
    } catch (error) {
        // Xử lý lỗi kết nối
        console.error("Error checking matchmaking status:", error);
    }
}

// Xử lý sự kiện nhấn nút tìm đối thủ
function findMatch() {
    // Gọi hàm tham gia ghép nối
    joinMatchmaking();
}

// Lấy và hiển thị trạng thái hàng đợi ghép nối
async function getMatchmakingStatus() {
    try {
        // Gửi yêu cầu đến endpoint trạng thái ghép nối
        const response = await fetch(`${API}/matchmaking/status`);
        // Kiểm tra nếu yêu cầu thành công
        if (response.ok) {
            // Phân tích JSON response
            const data = await response.json();
            // Cập nhật thông báo trạng thái
            document.getElementById("status").innerHTML = 
                `<i class="fas fa-users"></i> Số người đang chờ: ${data.waitingUsers}`;
        }
    } catch (error) {
        // Xử lý lỗi kết nối
        console.error("Error getting matchmaking status:", error);
    }
}

// Kiểm tra trạng thái khi trang được tải
window.onload = async function() {
    // Hiển thị tên người chơi
    const userJson = localStorage.getItem("user");
    if (userJson) {
        try {
            const user = JSON.parse(userJson);
            const usernameDisplay = document.getElementById("usernameDisplay");
            if (usernameDisplay && user.username) {
                usernameDisplay.textContent = user.username;
            }
        } catch (error) {
            console.error("Error parsing user data:", error);
        }
    }
    
    // Cleanup: Đảm bảo user không còn trong queue/match cũ
    const token = localStorage.getItem("token");
    if (token) {
        // Rời khỏi hàng đợi matchmaking (nếu có)
        try {
            await fetch(`${API}/matchmaking/leave`, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "Authorization": "Bearer " + token
                }
            });
        } catch (error) {
            // Ignore error
        }
    }
    
    // Disable nút Hủy tìm kiếm ban đầu
    const leaveBtn = document.querySelector('.btn-secondary');
    if (leaveBtn) {
        leaveBtn.disabled = true;
    }
    
    // Add animations to elements
    const elements = document.querySelectorAll('.info-card, .rating-card, .status-card, .action-buttons .btn');
    elements.forEach((el, index) => {
        setTimeout(() => {
            el.classList.add('animate__animated', 'animate__fadeInUp');
        }, 100 * index);
    });
    
    // Cập nhật điểm Elo của người dùng từ server
    updateUserRatingFromServer();
    
    // Lấy trạng thái hàng đợi ghép nối
    getMatchmakingStatus();
    // Làm mới trạng thái mỗi 10 giây
    setInterval(getMatchmakingStatus, 10000);
};

// Cập nhật điểm Elo của người dùng từ server
async function updateUserRatingFromServer() {
    try {
        // Lấy token từ localStorage
        const token = localStorage.getItem("token");
        // Kiểm tra nếu không có token
        if (!token) return;
        
        // Lấy thông tin người dùng từ localStorage
        const userJson = localStorage.getItem("user");
        // Kiểm tra nếu không có thông tin người dùng
        if (!userJson) return;
        
        // Phân tích thông tin người dùng
        const userObj = JSON.parse(userJson);
        // Lấy tên người dùng
        const username = userObj.username;
        // Kiểm tra nếu không có tên người dùng
        if (!username) return;
        
        // Gửi yêu cầu lấy thông tin người dùng cập nhật từ server
        const response = await fetch(`http://localhost:8080/api/users/${username}`, {
            // Thêm header xác thực
            headers: {
                "Authorization": "Bearer " + token
            }
        });
        
        // Kiểm tra nếu yêu cầu thành công
        if (response.ok) {
            // Phân tích JSON response
            const updatedUser = await response.json();
            // Cập nhật localStorage với điểm mới
            userObj.rating = updatedUser.rating;
            localStorage.setItem("user", JSON.stringify(userObj));
            
            // Cập nhật hiển thị
            updateRatingDisplay(userObj.rating);
        }
    } catch (error) {
        // Xử lý lỗi kết nối
        console.error("Error updating user rating:", error);
    }
}

// Cập nhật hiển thị điểm Elo trên giao diện
function updateRatingDisplay(rating) {
    // Lấy phần tử hiển thị điểm Elo
    let ratingElement = document.getElementById("userRating")
    // Kiểm tra nếu phần tử chưa tồn tại
    if (!ratingElement) {
        ratingElement = document.createElement("div")
        ratingElement.id = "userRating"
        ratingElement.className = "rating-card"

        const statusElement = document.getElementById("status")
        statusElement.parentNode.insertBefore(ratingElement, statusElement.parentNode.firstChild)
   }
    
    // Cập nhật nội dung hiển thị điểm Elo
    ratingElement.innerHTML = `
        <div class="rating-icon">⭐</div>
        <div class="rating-info">
            <span class="rating-label">Điểm Elo của bạn</span>
            <span class="rating-value">${rating}</span>
        </div>
    `
}

// Hiển thị modal lịch sử đấu
async function showMatchHistory() {
    const modal = document.getElementById('historyModal');
    modal.classList.add('show');
    
    const historyContent = document.getElementById('historyContent');
    historyContent.innerHTML = `
        <div class="loading-spinner">
            <i class="fas fa-spinner fa-spin"></i>
            <p>Đang tải lịch sử...</p>
        </div>
    `;
    
    try {
        const response = await fetch(`${API}/game/history`, {
            method: 'GET',
            headers: {
                'Authorization': 'Bearer ' + localStorage.getItem('token')
            }
        });
        
        if (response.ok) {
            const history = await response.json();
            displayHistory(history);
        } else {
            historyContent.innerHTML = `
                <div class="empty-history">
                    <i class="fas fa-exclamation-triangle"></i>
                    <p>Không thể tải lịch sử đấu</p>
                </div>
            `;
        }
    } catch (error) {
        console.error('Error loading history:', error);
        historyContent.innerHTML = `
            <div class="empty-history">
                <i class="fas fa-exclamation-triangle"></i>
                <p>Lỗi khi tải lịch sử đấu</p>
            </div>
        `;
    }
}

// Hiển thị danh sách lịch sử
function displayHistory(history) {
    const historyContent = document.getElementById('historyContent');
    
    if (!history || history.length === 0) {
        historyContent.innerHTML = `
            <div class="empty-history">
                <i class="fas fa-chess"></i>
                <p>Bạn chưa có trận đấu nào</p>
            </div>
        `;
        return;
    }
    
    let html = '';
    history.forEach(match => {
        const resultClass = match.result;
        const resultIcon = match.result === 'win' ? 'fa-trophy' : 
                          match.result === 'lose' ? 'fa-times-circle' : 'fa-handshake';
        const resultText = match.result === 'win' ? 'Thắng' : 
                          match.result === 'lose' ? 'Thua' : 'Hòa';
        
        const matchDate = new Date(match.endedAt).toLocaleString('vi-VN');
        
        html += `
            <div class="history-item" onclick="openReplay(${match.matchId})">
                <div class="history-header">
                    <div class="match-result ${resultClass}">
                        <i class="fas ${resultIcon}"></i>
                        ${resultText}
                    </div>
                    <div class="match-date">${matchDate}</div>
                </div>
                <div class="match-players">
                    <div class="player-info">
                        <i class="fas fa-chess-king"></i>
                        <span>${match.whitePlayer} (${match.whiteRating})</span>
                    </div>
                    <span>vs</span>
                    <div class="player-info">
                        <i class="fas fa-chess-king"></i>
                        <span>${match.blackPlayer} (${match.blackRating})</span>
                    </div>
                </div>
                <div class="match-stats">
                    <div class="stat-item">
                        <i class="fas fa-hashtag"></i>
                        <span>Trận #${match.matchId}</span>
                    </div>
                    <div class="stat-item">
                        <i class="fas fa-play-circle"></i>
                        <span>Xem lại</span>
                    </div>
                </div>
            </div>
        `;
    });
    
    historyContent.innerHTML = html;
}

// Đóng modal lịch sử
function closeHistoryModal() {
    const modal = document.getElementById('historyModal');
    modal.classList.remove('show');
}

// Biến replay
let replayBoard = null;
let replayGame = null;
let replayMoves = [];
let currentMoveIndex = -1;
let autoPlayInterval = null;
let isAutoPlaying = false;

// Mở modal replay trận đấu
async function openReplay(matchId) {
    closeHistoryModal();
    
    const modal = document.getElementById('replayModal');
    modal.classList.add('show');
    
    try {
        const response = await fetch(`${API}/game/replay/${matchId}`);
        
        if (response.ok) {
            const data = await response.json();
            initReplay(data);
        } else {
            alert('Không thể tải thông tin trận đấu');
            closeReplayModal();
        }
    } catch (error) {
        console.error('Error loading replay:', error);
        alert('Lỗi khi tải thông tin trận đấu');
        closeReplayModal();
    }
}

// Khởi tạo replay
function initReplay(data) {
    // Cập nhật thông tin
    document.getElementById('replayWhitePlayer').textContent = data.whitePlayer;
    document.getElementById('replayBlackPlayer').textContent = data.blackPlayer;
    
    const resultText = data.result === 'WHITE_WIN' ? `${data.whitePlayer} thắng` :
                      data.result === 'BLACK_WIN' ? `${data.blackPlayer} thắng` : 'Hòa';
    document.getElementById('replayResult').textContent = resultText;
    
    // Khởi tạo game và board
    replayGame = new Chess();
    replayMoves = data.moves;
    currentMoveIndex = -1;
    
    if (replayBoard) {
        replayBoard.destroy();
    }
    
    replayBoard = Chessboard('replayBoard', {
        position: 'start',
        pieceTheme: 'https://chessboardjs.com/img/chesspieces/wikipedia/{piece}.png',
        draggable: false
    });
    
    // Hiển thị danh sách nước đi
    displayMovesList();
}

// Hiển thị danh sách nước đi
function displayMovesList() {
    const movesList = document.getElementById('movesList');
    let html = '';
    
    replayMoves.forEach((move, index) => {
        const moveNumber = Math.floor(index / 2) + 1;
        const isWhite = index % 2 === 0;
        const displayText = isWhite ? `${moveNumber}. ${move.san}` : move.san;
        
        html += `<div class="move-item" onclick="goToMove(${index})">${displayText}</div>`;
    });
    
    movesList.innerHTML = html;
}

// Đi đến nước đi cụ thể
function goToMove(index) {
    if (index < -1 || index >= replayMoves.length) return;
    
    // Reset game
    replayGame.reset();
    
    // Thực hiện các nước đi đến index
    for (let i = 0; i <= index; i++) {
        replayGame.move(replayMoves[i].san);
    }
    
    currentMoveIndex = index;
    replayBoard.position(replayGame.fen());
    updateMoveHighlight();
}

// Cập nhật highlight nước đi
function updateMoveHighlight() {
    const moveItems = document.querySelectorAll('.move-item');
    moveItems.forEach((item, index) => {
        if (index === currentMoveIndex) {
            item.classList.add('active');
        } else {
            item.classList.remove('active');
        }
    });
}

// Nước đi đầu tiên
function replayFirst() {
    stopAutoPlay();
    goToMove(-1);
}

// Nước đi trước
function replayPrev() {
    stopAutoPlay();
    if (currentMoveIndex > -1) {
        goToMove(currentMoveIndex - 1);
    }
}

// Nước đi tiếp theo
function replayNext() {
    if (currentMoveIndex < replayMoves.length - 1) {
        goToMove(currentMoveIndex + 1);
    } else {
        stopAutoPlay();
    }
}

// Nước đi cuối cùng
function replayLast() {
    stopAutoPlay();
    goToMove(replayMoves.length - 1);
}

// Toggle auto play
function toggleAutoPlay() {
    if (isAutoPlaying) {
        stopAutoPlay();
    } else {
        startAutoPlay();
    }
}

// Bắt đầu auto play
function startAutoPlay() {
    isAutoPlaying = true;
    document.getElementById('playIcon').className = 'fas fa-pause';
    
    autoPlayInterval = setInterval(() => {
        if (currentMoveIndex < replayMoves.length - 1) {
            replayNext();
        } else {
            stopAutoPlay();
        }
    }, 1000); // 1 giây mỗi nước
}

// Dừng auto play
function stopAutoPlay() {
    isAutoPlaying = false;
    document.getElementById('playIcon').className = 'fas fa-play';
    
    if (autoPlayInterval) {
        clearInterval(autoPlayInterval);
        autoPlayInterval = null;
    }
}

// Đóng modal replay
function closeReplayModal() {
    stopAutoPlay();
    const modal = document.getElementById('replayModal');
    modal.classList.remove('show');
    
    if (replayBoard) {
        replayBoard.destroy();
        replayBoard = null;
    }
}