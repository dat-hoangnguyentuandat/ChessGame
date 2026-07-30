// UI Module - Xử lý giao diện người dùng, board, timer, modal

// Biến cho bộ đếm thời gian
let timerInterval = null;
let currentTimeLeft = 60; // 60 seconds = 1 minute
let currentPlayerTurn = 'white'; // Người chơi hiện tại đang đến lượt

// Khởi tạo bàn cờ
function initBoard(enableDraggable = false) {
    const boardElement = document.getElementById('board');
    if (!boardElement) {
        return;
    }
    
    const config = {
        position: game ? game.fen() : 'start',
        pieceTheme: 'https://chessboardjs.com/img/chesspieces/wikipedia/{piece}.png',
        onDrop: onDrop,
        orientation: currentPlayer === 'black' ? 'black' : 'white',
        draggable: enableDraggable,
        dropOffBoard: 'snapback',
        onDragStart: onDragStart,
        onSnapEnd: onSnapEnd,
        sparePieces: false
    };
    
    board = Chessboard('board', config);
    
    // Fix z-index cho quân cờ đang kéo
    fixDraggingZIndex();
    
    // Thêm event listener cho click vào quân cờ
    addSquareClickListeners();
}

// Fix z-index cho quân cờ đang được kéo
function fixDraggingZIndex() {
    // Sử dụng setInterval để check và fix quân cờ đang kéo
    setInterval(function() {
        // Tìm tất cả img trong document
        const allImages = document.querySelectorAll('img');
        allImages.forEach(function(img) {
            const style = img.getAttribute('style') || '';
            
            // Fix bất kỳ img nào có left/top trong style (đang kéo)
            if (style.includes('left') && style.includes('top')) {
                // Chỉ fix nếu chưa được fix (tránh spam)
                if (img.style.position !== 'fixed' || img.style.zIndex !== '999999') {
                    img.style.position = 'fixed';
                    img.style.zIndex = '999999';
                }
            }
        });
    }, 50); // Check mỗi 50ms
}

// Hàm xử lý khi bắt đầu kéo quân cờ
function onDragStart(source, piece, position, orientation) {
    if (!game) return false;
    
    const isWhiteTurn = game.turn() === 'w';
    const canMove = (currentPlayer === 'white' && isWhiteTurn) || 
                   (currentPlayer === 'black' && !isWhiteTurn);
    
    if (!canMove) {
        return false;
    }
    
    // Xóa highlight khi bắt đầu kéo
    removeHighlights();
    selectedSquare = null;
    
    // Highlight ô nguồn và các nước đi hợp lệ
    highlightSquare(source);
    highlightPossibleMoves(source);
    
    return true;
}

// Hàm xử lý khi kết thúc animation
function onSnapEnd() {
    if (board && game) {
        board.position(game.fen());
    }
    // Xóa highlight sau khi di chuyển
    removeHighlights();
    selectedSquare = null;
}

// Xử lý thả quân cờ
function onDrop(source, target) {
    if (!game) {
        alert("Trò chơi chưa sẵn sàng. Vui lòng chờ...");
        return 'snapback';
    }
    
    const isWhiteTurn = game.turn() === 'w';
    const canMove = (currentPlayer === 'white' && isWhiteTurn) || 
                   (currentPlayer === 'black' && !isWhiteTurn);
    
    if (!canMove) {
        if (currentPlayer === 'spectator') {
            alert("Bạn là khán giả, không thể di chuyển quân!");
        } else {
            alert(`Chưa đến lượt bạn! Lượt đi hiện tại: ${isWhiteTurn ? "Trắng" : "Đen"}`);
        }
        return 'snapback';
    }
    
    if (source === target) {
        return 'snapback';
    }
    
    const tempGame = new Chess(game.fen());
    const move = tempGame.move({
        from: source,
        to: target,
        promotion: 'q'
    });
    
    if (move === null) {
        alert("Nước đi không hợp lệ!");
        return 'snapback';
    }
    
    const piece = game.get(source);
    const targetPiece = game.get(target);
    
    if (piece && targetPiece && targetPiece.type === 'q' && piece.color !== targetPiece.color) {
        if (!confirm(`Bạn có chắc chắn muốn ăn quân Hậu của đối phương không?`)) {
            return 'snapback';
        }
    }
    
    game.move({
        from: source,
        to: target,
        promotion: 'q'
    });
    
    stopTimer();
    
    let localGameOverMessage = "";
    let gameResult = "";
    
    if (game.game_over()) {
        if (game.in_checkmate()) {
            // Trong trường hợp checkmate:
            // - game.turn() trả về lượt của người BỊ CHIẾU HẾT (người thua)
            // - Người thắng là người ĐỐI DIỆN với game.turn()
            const loser = game.turn(); // 'w' hoặc 'b' - người bị chiếu hết
            const winner = loser === 'w' ? 'black' : 'white'; // Người thắng là người đối diện
            const winnerName = winner === 'white' ? 'Trắng' : 'Đen';
            localGameOverMessage = `${winnerName} thắng!`;
            gameResult = "win";
        } else if (game.in_stalemate()) {
            localGameOverMessage = "Stalemate! Ván cờ hòa!";
            gameResult = "draw";
        } else if (game.in_draw()) {
            localGameOverMessage = "Ván cờ hòa!";
            gameResult = "draw";
        } else if (game.in_threefold_repetition()) {
            localGameOverMessage = "Lặp lại vị trí 3 lần! Ván cờ hòa!";
            gameResult = "draw";
        } else if (game.insufficient_material()) {
            localGameOverMessage = "Không đủ quân để chiếu hết! Ván cờ hòa!";
            gameResult = "draw";
        }
    }
    
    if (board) {
        board.position(game.fen());
    }
    
    sendMoveToServer(move, gameResult, localGameOverMessage);
    
    if (game.history().length > 0) {
        startTimer();
    }
    
    if (localGameOverMessage) {
        // Set biến toàn cục
        gameOverMessage = localGameOverMessage;
        showGameOverModal(localGameOverMessage, gameResult);
        
        if (board) {
            board.draggable = false;
        }
    }
}

// Cập nhật các thanh thông tin người chơi
function updatePlayerBars(whiteInfo, blackInfo) {
    const isSpectator = (currentPlayer === 'spectator');
    const isBlack = (currentPlayer === 'black');

    const bottomPlayerInfo = (isBlack && !isSpectator) ? blackInfo : whiteInfo;
    const topPlayerInfo = (isBlack && !isSpectator) ? whiteInfo : blackInfo;

    const bottomPlayerColorName = (isBlack && !isSpectator) ? 'Đen' : 'Trắng';
    const topPlayerColorName = (isBlack && !isSpectator) ? 'Trắng' : 'Đen';
    
    const bottomPlayerNameEl = document.getElementById('bottomPlayerName');
    const bottomPlayerRatingEl = document.getElementById('bottomPlayerRating');
    const bottomPlayerColorEl = document.getElementById('bottomPlayerColor');
    
    const topPlayerNameEl = document.getElementById('topPlayerName');
    const topPlayerRatingEl = document.getElementById('topPlayerRating');
    const topPlayerColorEl = document.getElementById('topPlayerColor');

    if (bottomPlayerNameEl) bottomPlayerNameEl.textContent = `${isSpectator ? 'Người chơi' : 'Bạn'}: ${bottomPlayerInfo.username}`;
    if (bottomPlayerRatingEl) bottomPlayerRatingEl.textContent = bottomPlayerInfo.rating || 1200;
    if (bottomPlayerColorEl) bottomPlayerColorEl.textContent = `Quân ${bottomPlayerColorName}`;
    
    if (topPlayerNameEl) topPlayerNameEl.textContent = `${isSpectator ? 'Người chơi' : 'Đối thủ'}: ${topPlayerInfo.username}`;
    if (topPlayerRatingEl) topPlayerRatingEl.textContent = topPlayerInfo.rating || 1200;
    if (topPlayerColorEl) topPlayerColorEl.textContent = `Quân ${topPlayerColorName}`;
}

// Bắt đầu bộ đếm thời gian
function startTimer() {
    stopTimer();
    
    currentTimeLeft = 60;
    updateTimerDisplay();
    
    timerInterval = setInterval(() => {
        currentTimeLeft--;
        updateTimerDisplay();
        
        if (currentTimeLeft <= 0) {
            handleTimeout();
        }
    }, 1000);
}

// Dừng bộ đếm thời gian
function stopTimer() {
    if (timerInterval) {
        clearInterval(timerInterval);
        timerInterval = null;
    }
}

// Cập nhật hiển thị bộ đếm thời gian
function updateTimerDisplay() {
    const minutes = Math.floor(currentTimeLeft / 60);
    const seconds = currentTimeLeft % 60;
    const timeStr = `Thời gian: ${minutes}:${seconds < 10 ? "0" + seconds : seconds}`;
    
    const timerElements = [document.getElementById("timer"), document.getElementById("timer2")];

    timerElements.forEach(timerElement => {
        if (timerElement) {
            const iconClass = timerElement.id === 'timer' ? 'fa-clock' : 'fa-hourglass-half';
            timerElement.innerHTML = `<i class="fas ${iconClass}"></i> ${timeStr}`;
            
            if (currentTimeLeft <= 10) {
                timerElement.classList.add('critical-time');
            } else {
                timerElement.classList.remove('critical-time');
            }
        }
    });
}

// Xử lý khi hết thời gian
function handleTimeout() {
    stopTimer();
    
    const loser = currentPlayerTurn === 'white' ? whitePlayer : blackPlayer;
    const winner = currentPlayerTurn === 'white' ? blackPlayer : whitePlayer;
    
    sendTimeoutToServer(loser, winner);
}

// Hiển thị hộp thoại kết thúc trò chơi
function showGameOverModal(message, result) {
    const modal = document.getElementById('gameOverModal');
    const modalContent = modal.querySelector('.modal-content');
    const messageElement = document.getElementById('modalMessage');
    const resultElement = document.getElementById('modalResult');
    const iconElement = document.getElementById('modalIcon');
    const leaveButton = document.getElementById('leaveButton');
    const stayButton = document.getElementById('stayButton');
    
    messageElement.textContent = message;
    
    if (result === "win") {
        resultElement.textContent = '';
        iconElement.className = 'fas fa-trophy fa-2x';
    } else if (result === "lose") {
        resultElement.textContent = '';
        iconElement.className = 'fas fa-heart-broken fa-2x';
    } else {
        resultElement.textContent = 'Trận đấu kết thúc hòa.';
        iconElement.className = 'fas fa-handshake fa-2x';
    }
    
    leaveButton.onclick = async function() {
        modal.style.display = 'none';
        // Rời khỏi trận đấu hiện tại (xóa khỏi userToMatch)
        await leaveMatch();
        // Rời khỏi hàng đợi matchmaking (nếu có)
        await leaveMatchmakingQueue();
        window.location.href = 'lobby.html';
    };
    
    stayButton.onclick = function() {
        modal.style.display = 'none';
        if (board) {
            board.draggable = false;
        }
    };
    
    modal.style.display = 'flex';
    modalContent.classList.remove('animate__fadeOut');
    modalContent.classList.add('animate__fadeInDown');
}

// Cuộn xuống cuối phần tử
function scrollToBottom(elementId) {
    const element = document.getElementById(elementId);
    if (element) {
        element.scrollTop = element.scrollHeight;
    }
}

// Thêm nước đi vào moves box
function addMoveToBox(san, player) {
    const moveElement = document.createElement('div');
    moveElement.innerHTML = `<i class="fas fa-chess"></i> <b>Nước đi:</b> ${player} chơi ${san}`;
    moveElement.style.backgroundColor = 'rgba(40, 180, 130, 0.1)';
    moveElement.style.borderLeft = '3px solid #28b485';
    moveElement.style.padding = '8px';
    moveElement.style.marginBottom = '5px';
    moveElement.style.borderRadius = '4px';
    document.getElementById("movesBox").appendChild(moveElement);
    scrollToBottom("movesBox");
}

// Cập nhật chỉ báo lượt đi
function updateTurnIndicator() {
    if (game) {
        currentPlayerTurn = game.turn() === 'w' ? 'white' : 'black';
    }
}

// Xử lý game over
function handleGameOver() {
    // Logic xử lý game over nếu cần
}

// Biến lưu ô đang được chọn
let selectedSquare = null;

// Thêm event listener cho click vào các ô
function addSquareClickListeners() {
    // Đợi một chút để board được render
    setTimeout(() => {
        const squares = document.querySelectorAll('.square-55d63');
        squares.forEach(square => {
            square.addEventListener('click', function() {
                onSquareClick(this);
            });
        });
    }, 500);
}

// Xử lý khi click vào ô
function onSquareClick(square) {
    if (!game) return;
    
    // Kiểm tra xem có phải lượt của người chơi không
    const isWhiteTurn = game.turn() === 'w';
    const canMove = (currentPlayer === 'white' && isWhiteTurn) || 
                   (currentPlayer === 'black' && !isWhiteTurn);
    
    if (!canMove) return;
    
    // Lấy tên ô (vd: e2, e4)
    const squareName = square.getAttribute('data-square');
    if (!squareName) return;
    
    // Lấy quân cờ trên ô này
    const piece = game.get(squareName);
    
    // Nếu đã có ô được chọn
    if (selectedSquare) {
        // Nếu click vào quân cờ khác của mình, chuyển sang chọn quân đó
        if (piece && 
            ((isWhiteTurn && piece.color === 'w') || 
             (!isWhiteTurn && piece.color === 'b'))) {
            // Xóa highlight cũ
            removeHighlights();
            // Chọn quân mới
            selectedSquare = squareName;
            highlightSquare(squareName);
            highlightPossibleMoves(squareName);
            return;
        }
        
        // Nếu click vào ô trống hoặc quân đối phương, bỏ chọn
        removeHighlights();
        selectedSquare = null;
        return;
    }
    
    // Nếu click vào quân cờ của mình lần đầu
    if (piece && 
        ((isWhiteTurn && piece.color === 'w') || 
         (!isWhiteTurn && piece.color === 'b'))) {
        
        selectedSquare = squareName;
        highlightSquare(squareName);
        highlightPossibleMoves(squareName);
    }
}

// Highlight ô được chọn
function highlightSquare(square) {
    const squareEl = document.querySelector(`[data-square="${square}"]`);
    if (squareEl) {
        squareEl.classList.add('highlight-square');
    }
}

// Highlight các nước đi hợp lệ
function highlightPossibleMoves(square) {
    const moves = game.moves({ square: square, verbose: true });
    
    moves.forEach(move => {
        const squareEl = document.querySelector(`[data-square="${move.to}"]`);
        if (squareEl) {
            squareEl.classList.add('highlight-possible-move');
            
            // Nếu là nước ăn quân, thêm class khác
            if (move.captured) {
                squareEl.classList.add('highlight-capture');
            }
        }
    });
}

// Xóa tất cả highlight
function removeHighlights() {
    const squares = document.querySelectorAll('.square-55d63');
    squares.forEach(square => {
        square.classList.remove('highlight-square');
        square.classList.remove('highlight-possible-move');
        square.classList.remove('highlight-capture');
    });
}
