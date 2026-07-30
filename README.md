# Chess Game - Traditional Socket Implementation

This is a traditional socket-based implementation of a chess game that maintains the same functionalities as the chessgame1 folder but uses traditional socket communication instead of WebSocket.

## Features

- User registration and login
- Matchmaking system
- Real-time multiplayer chess game
- Chat functionality between players
- Move validation using chess.js library
- Visual chessboard using chessboard.js library
- Game state management (check, checkmate, stalemate, etc.)
- Elo rating system

## Project Structure

```
ChessGame/
├── src/
│   ├── chessgame/
│   │   ├── model/          # Database access classes
│   │   ├── dto/            # Data Transfer Objects
│   │   ├── server/         # Server-side classes
│   │   └── client/         # Client-side classes
├── web/                    # Web frontend files (HTML, CSS, JS)
│   ├── index.html          # Login/registration page
│   ├── lobby.html          # Matchmaking lobby
│   ├── game.html           # Game board
│   ├── css/                # Stylesheets
│   └── js/                 # JavaScript files
├── lib/                    # Library dependencies (Gson)
├── build/                  # Compiled classes
├── nbproject/              # NetBeans project files
├── build.xml               # Ant build file
└── README.md               # This file
```

## How to Build and Run

### Prerequisites

- Java JDK 8 or higher
- Modern web browser
- Apache Ant (for building)

### Building the Project

1. Open the project in NetBeans
2. Right-click on the project and select "Clean and Build"

Or using command line:
```bash
ant clean
ant compile
```

### Running the Server

1. In NetBeans, right-click on the project and select "Run"
2. Or run the main class `chessgame.server.Server`

### Accessing the Web Interface

1. Open a web browser
2. Navigate to `http://localhost:8080/index.html`

## How to Play

1. **Registration and Login**
   - Open `index.html` in a web browser
   - Register a new account or login with existing credentials

2. **Matchmaking**
   - After login, you'll be redirected to the lobby
   - Click "Tìm đối thủ" to join the matchmaking queue
   - Wait for another player to join

3. **Playing the Game**
   - Once a match is found, you'll be redirected to the game page
   - Drag and drop pieces to make moves
   - The game validates moves using chess.js
   - Players take turns automatically

4. **Chatting**
   - Type messages in the chat input box and press Enter or click "Gửi"

5. **Game End**
   - Game automatically detects checkmate, stalemate, and other end conditions
   - Players can choose to leave or stay after game end

## Technical Details

### Communication Protocol

The web client communicates with the server using REST API calls:

- `POST /api/users/register` - User registration
- `POST /api/users/login` - User login
- `POST /api/matchmaking/join` - Join matchmaking queue
- `POST /api/matchmaking/leave` - Leave matchmaking queue
- `GET /api/game/match/{matchId}` - Get match information
- `POST /api/game/move` - Send a move
- `POST /api/game/chat` - Send a chat message
- `GET /api/game/messages/{matchId}` - Get new messages
- `POST /api/game/leave` - Leave a match

### Libraries Used

- **Gson** - For JSON serialization/deserialization
- **chess.js** - For chess move validation (client-side)
- **chessboard.js** - For chessboard visualization (client-side)

## Directory Structure Compared to chessgame1

| chessgame1 (Spring Boot) | ChessGame (Traditional Sockets) |
|--------------------------|---------------------------------|
| WebSocket communication  | REST API calls with polling     |
| Spring Boot framework    | Traditional Java sockets        |
| Maven build system       | Ant build system                |
| Embedded Tomcat server   | Custom socket server            |

## Limitations

- No database persistence (uses in-memory data structures)
- Polling-based communication (less efficient than WebSocket)
- No HTTPS support
- Limited to two players per match
- No AI opponent

## Future Improvements

- Add database support for persistent game state
- Implement user authentication
- Add game replay functionality
- Create AI opponent
- Add HTTPS support
- Implement tournament mode