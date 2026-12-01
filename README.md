# Distributed Chat App

A multi-user, multi-room terminal chat application built in Java using TCP sockets and multithreading.

## Features

- **Multi-User & Multi-Room Chat**: Users join `#general` by default and can create or switch rooms with `/join <room>`.
- **Password Protection**: Server requires a password (`1234` by default) before admitting clients.
- **Private Messaging**: Send direct messages to specific users with `/msg <user> <message>`.
- **File Sharing**: Send files to other connected users with `/file <user> <filepath>` (Base64-encoded transfer; saved in `received_files/`).
- **Admin Moderation**: Server console (and promoted admins) can `/makeadmin <user>`, `/kick <user>`, or `/ban <user>`.
- **Emoji Shortcuts**: Converts shortcuts like `:smile:`, `:heart:`, `:fire:`, `:thumbs:`, `:party:` into emojis.
- **Per-User ANSI Colors & Timestamps**: Each connected user is assigned a distinct terminal color and messages include `[HH:mm:ss]` timestamps.
- **Auto-Reconnect**: Clients automatically retry connecting every 3 seconds if the server is unavailable.
- **Chat Logging**: Room messages and private messages are logged to `chat_log.txt`.

## Project Structure

```text
chat/
├── src/
│   ├── ChatServer.java    # Multithreaded TCP chat server & console admin
│   └── ChatClient.java    # TCP chat client with auto-reconnect & file transfer
├── compile.ps1 / .bat     # Compile Java sources into bin/
├── run_server.ps1         # Start the chat server
├── run_client.ps1         # Start a chat client
├── start_all.ps1          # Step-by-step launcher for server + 2 clients
├── server.bat             # Windows batch launcher for server
├── client.bat             # Windows batch launcher for client
└── .gitignore             # Excludes bin/, *.class, received_files/, chat_log.txt
```

## Prerequisites

- **Java JDK** (e.g. Android Studio JBR or any JDK 17+)

## How to Run (Windows PowerShell)

### 1. Compile
```powershell
cd C:\Users\Exam\Desktop\chat
& "C:\Program Files\Android\Android Studio\jbr\bin\javac.exe" -d bin src\ChatServer.java src\ChatClient.java
```
*(Or if `javac` is on your PATH: `javac -d bin src\ChatServer.java src\ChatClient.java`)*

### 2. Start the Server (Window 1)
```powershell
cd C:\Users\Exam\Desktop\chat
& "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -cp bin ChatServer
```

### 3. Start Clients (Open a separate PowerShell window per user)

**With auto-login (username + password):**
```powershell
cd C:\Users\Exam\Desktop\chat; & "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -cp bin ChatClient localhost 5000 addisu 1234
```

**With manual password prompt:**
```powershell
cd C:\Users\Exam\Desktop\chat; & "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -cp bin ChatClient localhost 5000 amanuel
```

**Connecting from another PC on the same Wi-Fi/LAN:**
Replace `localhost` with the server machine's IPv4 address (found via `ipconfig`):
```powershell
java -cp bin ChatClient 192.168.1.5 5000 Bob 1234
```

## Commands

### Server Console Commands (type in the Server window)
| Command | Description |
|---------|-------------|
| `/makeadmin <user>` | Promote a connected user to admin |
| `/kick <user>` | Disconnect a user (can rejoin) |
| `/ban <user>` | Disconnect and block user's name and IP (in memory) |
| `/users` | List all online users and their rooms |

### Client Chat Commands (type in a Client window)
| Command | Description |
|---------|-------------|
| `/join <room>` | Join or create a chat room |
| `/msg <user> <text>` | Send a private message |
| `/file <user> <filepath>` | Send a file to a user (saved to `received_files/`) |
| `/users` | List online users |
| `/rooms` | List active rooms |
| `/emojis` | Show available emoji shortcuts |
| `/quit` or `/exit` | Disconnect from the server |
| `/kick <user>` | Kick a user *(admin only)* |
| `/ban <user>` | Ban a user *(admin only)* |
| `/makeadmin <user>` | Promote a user to admin *(admin only)* |

### Supported Emoji Shortcuts
`:smile:` 😊 | `:laugh:` 😂 | `:heart:` ❤️ | `:fire:` 🔥 | `:thumbs:` 👍 | `:sad:` 😢 | `:angry:` 😠 | `:wave:` 👋 | `:star:` ⭐ | `:check:` ✅ | `:x:` ❌ | `:party:` 🎉
