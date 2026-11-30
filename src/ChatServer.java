import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/**
 * Distributed Chat System - Server
 * Features: Rooms, Password, Ban/Kick, File Relay, Emojis, Colors
 */
public class ChatServer {

    private static final int    DEFAULT_PORT    = 5000;
    private static final String LOG_FILE        = "chat_log.txt";
    static final         String SERVER_PASSWORD = "1234";   // ← Change this!
    static final         String ADMIN_USERNAME  = "addisu";  // ← Your admin username

    // ── ANSI colors ──────────────────────────────────────────────────────
    static final String[] COLORS = {
        "\u001B[32m", "\u001B[33m", "\u001B[34m",
        "\u001B[35m", "\u001B[36m", "\u001B[31m",
    };
    static final String RESET = "\u001B[0m";
    static final String BOLD  = "\u001B[1m";
    private static int colorIndex = 0;

    // ── State ─────────────────────────────────────────────────────────────
    private static final CopyOnWriteArrayList<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private static final ConcurrentHashMap<String, CopyOnWriteArrayList<ClientHandler>> rooms = new ConcurrentHashMap<>();
    private static final Set<String> bannedIPs   = ConcurrentHashMap.newKeySet();
    private static final Set<String> bannedNames = ConcurrentHashMap.newKeySet();

    // ── Emoji map ─────────────────────────────────────────────────────────
    private static final Map<String, String> EMOJIS = new LinkedHashMap<>();
    static {
        EMOJIS.put(":smile:",  "\uD83D\uDE0A");
        EMOJIS.put(":laugh:",  "\uD83D\uDE02");
        EMOJIS.put(":heart:",  "\u2764\uFE0F");
        EMOJIS.put(":fire:",   "\uD83D\uDD25");
        EMOJIS.put(":thumbs:", "\uD83D\uDC4D");
        EMOJIS.put(":sad:",    "\uD83D\uDE22");
        EMOJIS.put(":angry:",  "\uD83D\uDE20");
        EMOJIS.put(":wave:",   "\uD83D\uDC4B");
        EMOJIS.put(":star:",   "\u2B50");
        EMOJIS.put(":check:",  "\u2705");
        EMOJIS.put(":x:",      "\u274C");
        EMOJIS.put(":party:",  "\uD83C\uDF89");
    }

    // ── Main ─────────────────────────────────────────────────────────────
    public static void main(String[] args) throws IOException {
        int port = (args.length > 0) ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        rooms.put("general", new CopyOnWriteArrayList<>());

        System.out.println("\u2554\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2557");
        System.out.println("\u2551   Distributed Chat Server Started    \u2551");
        System.out.println("\u255A\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u255D");
        System.out.println("  Port     : " + port);
        System.out.println("  Password : " + SERVER_PASSWORD);
        System.out.println("  Log file : " + LOG_FILE);
        System.out.println("  Waiting for clients...\n");
        log("=== SERVER STARTED === Port: " + port);

        // ── Server console commands (type in server window) ───────────────
        Thread consoleThread = new Thread(() -> {
            Scanner console = new Scanner(System.in);
            System.out.println("  Server commands: /makeadmin <user>  /kick <user>  /ban <user>  /users\n");
            while (true) {
                String cmd = console.nextLine().trim();
                if (cmd.startsWith("/makeadmin ")) {
                    String name = cmd.substring(11).trim();
                    ClientHandler t = findClient(name);
                    if (t == null) { System.out.println("[SERVER] User '" + name + "' not found."); }
                    else {
                        t.isAdmin = true;
                        t.sendMessage("SERVER: You have been promoted to " + BOLD + "ADMIN" + RESET + " by the server owner!");
                        broadcastToRoom("*** " + t.color + name + RESET + " is now an ADMIN! ***", t.getRoom(), null);
                        System.out.println("[SERVER] " + name + " is now admin.");
                    }
                } else if (cmd.startsWith("/kick ")) {
                    String name = cmd.substring(6).trim();
                    ClientHandler t = findClient(name);
                    if (t == null) { System.out.println("[SERVER] User '" + name + "' not found."); }
                    else {
                        t.sendMessage("SERVER: You have been KICKED by the server owner!");
                        broadcastToRoom("*** " + name + " was KICKED by server ***", t.getRoom(), null);
                        try { t.getSocket().close(); } catch (IOException ignored) {}
                        System.out.println("[SERVER] " + name + " kicked.");
                    }
                } else if (cmd.startsWith("/ban ")) {
                    String name = cmd.substring(5).trim();
                    ClientHandler t = findClient(name);
                    if (t == null) { System.out.println("[SERVER] User '" + name + "' not found."); }
                    else {
                        bannedNames.add(name.toLowerCase());
                        bannedIPs.add(t.getSocket().getInetAddress().getHostAddress());
                        t.sendMessage("SERVER: You have been BANNED!");
                        broadcastToRoom("*** " + name + " was BANNED by server ***", t.getRoom(), null);
                        try { t.getSocket().close(); } catch (IOException ignored) {}
                        System.out.println("[SERVER] " + name + " banned.");
                    }
                } else if (cmd.equalsIgnoreCase("/users")) {
                    System.out.println("[SERVER] Online users (" + clients.size() + "):");
                    for (ClientHandler c : clients)
                        System.out.println("  - " + c.getUsername() + " [" + c.getRoom() + "]" + (c.isAdmin ? " [ADMIN]" : ""));
                } else {
                    System.out.println("  Commands: /makeadmin <user>  /kick <user>  /ban <user>  /users");
                }
            }
        });
        consoleThread.setDaemon(true);
        consoleThread.start();

        ServerSocket serverSocket = new ServerSocket(port);
        while (true) {
            Socket clientSocket = serverSocket.accept();
            String ip = clientSocket.getInetAddress().getHostAddress();
            if (bannedIPs.contains(ip)) {
                try {
                    PrintWriter pw = new PrintWriter(clientSocket.getOutputStream(), true);
                    pw.println("SERVER: You are BANNED from this server.");
                    clientSocket.close();
                } catch (IOException ignored) {}
                continue;
            }
            ClientHandler handler = new ClientHandler(clientSocket);
            clients.add(handler);
            new Thread(handler).start();
        }
    }

    // ── Broadcast to room ─────────────────────────────────────────────────
    public static void broadcastToRoom(String message, String room, ClientHandler sender) {
        String timestamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
        String formatted = "[" + timestamp + "][" + room + "] " + message;
        System.out.println(formatted);
        log(formatted);
        CopyOnWriteArrayList<ClientHandler> roomClients = rooms.get(room);
        if (roomClients != null)
            for (ClientHandler c : roomClients) c.sendMessage(formatted);
    }

    // ── Private message ───────────────────────────────────────────────────
    public static boolean sendPrivateMessage(String from, String to, String message, ClientHandler sender) {
        String timestamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
        for (ClientHandler c : clients) {
            if (c.getUsername() != null && c.getUsername().equalsIgnoreCase(to)) {
                c.sendMessage("[" + timestamp + "][PM from " + from + "] " + message);
                sender.sendMessage("[" + timestamp + "][PM to " + to + "] " + message);
                log("[PM] " + from + " -> " + to + ": " + message);
                return true;
            }
        }
        return false;
    }

    // ── Move client to room ───────────────────────────────────────────────
    public static void moveClientToRoom(ClientHandler client, String newRoom) {
        String oldRoom = client.getRoom();
        if (oldRoom != null && rooms.containsKey(oldRoom)) {
            rooms.get(oldRoom).remove(client);
            broadcastToRoom("*** " + client.color + client.getUsername() + RESET + " left ***", oldRoom, client);
        }
        rooms.putIfAbsent(newRoom, new CopyOnWriteArrayList<>());
        rooms.get(newRoom).add(client);
        client.setRoom(newRoom);
        broadcastToRoom("*** " + client.color + client.getUsername() + RESET + " joined! ***", newRoom, client);
        client.sendMessage("SERVER: You are now in room [" + newRoom + "]");
    }

    public static void removeClient(ClientHandler h) {
        clients.remove(h);
        String room = h.getRoom();
        if (room != null && rooms.containsKey(room)) rooms.get(room).remove(h);
    }

    public static ClientHandler findClient(String name) {
        for (ClientHandler c : clients)
            if (c.getUsername() != null && c.getUsername().equalsIgnoreCase(name)) return c;
        return null;
    }

    public static String replaceEmojis(String msg) {
        for (Map.Entry<String, String> e : EMOJIS.entrySet())
            msg = msg.replace(e.getKey(), e.getValue());
        return msg;
    }

    private static synchronized void log(String message) {
        try (FileWriter fw = new FileWriter(LOG_FILE, true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.println(message);
        } catch (IOException e) {
            System.out.println("[!] Log error: " + e.getMessage());
        }
    }

    public static CopyOnWriteArrayList<ClientHandler> getAllClients() { return clients; }
    public static ConcurrentHashMap<String, CopyOnWriteArrayList<ClientHandler>> getRooms() { return rooms; }
    public static Set<String> getBannedIPs()   { return bannedIPs;   }
    public static Set<String> getBannedNames() { return bannedNames; }

    // ════════════════════════════════════════════════════════════════════════
    static class ClientHandler implements Runnable {

        private final Socket   socket;
        private PrintWriter    out;
        private BufferedReader in;
        private String  username;
        String  color = "";
        private String  currentRoom = "general";
        private boolean isAdmin     = false;

        ClientHandler(Socket socket) { this.socket = socket; }

        @Override
        public void run() {
            try {
                out = new PrintWriter(socket.getOutputStream(), true);
                in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                // ── Password check ───────────────────────────────────────
                sendMessage("SERVER: Enter server password:");
                String pwd = in.readLine();
                if (pwd == null || !pwd.trim().equals(SERVER_PASSWORD)) {
                    sendMessage("SERVER: Wrong password! Disconnected.");
                    socket.close();
                    clients.remove(this);
                    return;
                }

                // ── Username ─────────────────────────────────────────────
                sendMessage("SERVER: Enter your username:");
                username = in.readLine();
                if (username == null || username.isBlank()) username = "User" + socket.getPort();
                username = username.trim();

                if (bannedNames.contains(username.toLowerCase())) {
                    sendMessage("SERVER: You are BANNED from this server.");
                    socket.close();
                    clients.remove(this);
                    return;
                }

                // ── Assign color ─────────────────────────────────────────
                synchronized (ChatServer.class) {
                    color = COLORS[colorIndex % COLORS.length];
                    colorIndex++;
                }

                rooms.get("general").add(this);
                System.out.println("  [+] " + username + (isAdmin ? " [ADMIN]" : "") + " from " + socket.getInetAddress().getHostAddress());
                broadcastToRoom("*** " + color + username + RESET + (isAdmin ? " [ADMIN]" : "") + " joined! ***", currentRoom, this);
                sendMessage("SERVER: Welcome " + color + BOLD + username + RESET + "! Room: [general] | Type /help");

                // ── Message loop ──────────────────────────────────────────
                String message;
                while ((message = in.readLine()) != null) {
                    message = message.trim();
                    if (message.isEmpty()) continue;

                    if (message.equalsIgnoreCase("/quit") || message.equalsIgnoreCase("/exit")) {
                        break;

                    } else if (message.equalsIgnoreCase("/help")) {
                        sendHelp();

                    } else if (message.equalsIgnoreCase("/users")) {
                        showUsers();

                    } else if (message.equalsIgnoreCase("/rooms")) {
                        showRooms();

                    } else if (message.equalsIgnoreCase("/emojis")) {
                        showEmojis();

                    } else if (message.startsWith("/join ")) {
                        String room = message.substring(6).trim().toLowerCase();
                        if (room.isEmpty()) sendMessage("SERVER: Usage: /join <room>");
                        else moveClientToRoom(this, room);

                    } else if (message.startsWith("/msg ")) {
                        String[] p = message.split(" ", 3);
                        if (p.length < 3) sendMessage("SERVER: Usage: /msg <user> <message>");
                        else if (!sendPrivateMessage(username, p[1], p[2], this))
                            sendMessage("SERVER: User '" + p[1] + "' not found.");

                    } else if (message.startsWith("/file ")) {
                        // Relay file: /file <user> <filename:base64>
                        String[] p = message.split(" ", 3);
                        if (p.length < 3) sendMessage("SERVER: Usage: /file <user> <filepath>");
                        else {
                            ClientHandler target = findClient(p[1]);
                            if (target == null) sendMessage("SERVER: User '" + p[1] + "' not found.");
                            else {
                                target.sendMessage("[FILE:" + username + ":" + p[2] + "]");
                                sendMessage("SERVER: File sent to " + p[1] + " successfully!");
                            }
                        }

                    } else if (message.startsWith("/kick ")) {
                        if (!isAdmin) { sendMessage("SERVER: Admins only!"); continue; }
                        kickUser(message.substring(6).trim(), false);

                    } else if (message.startsWith("/ban ")) {
                        if (!isAdmin) { sendMessage("SERVER: Admins only!"); continue; }
                        kickUser(message.substring(5).trim(), true);

                    } else if (message.startsWith("/makeadmin ")) {
                        if (!isAdmin) { sendMessage("SERVER: Admins only!"); continue; }
                        makeAdmin(message.substring(11).trim());

                    } else {
                        broadcastToRoom(color + BOLD + username + RESET + ": " + replaceEmojis(message), currentRoom, this);
                    }
                }

            } catch (IOException e) {
                if (username != null) System.out.println("  [!] " + username + ": " + e.getMessage());
            } finally {
                disconnect();
            }
        }

        private void makeAdmin(String targetName) {
            ClientHandler target = findClient(targetName);
            if (target == null) { sendMessage("SERVER: User '" + targetName + "' not found."); return; }
            target.isAdmin = true;
            target.sendMessage("SERVER: You have been promoted to " + BOLD + "ADMIN" + RESET + "!");
            broadcastToRoom("*** " + target.color + targetName + RESET + " is now an ADMIN! ***", currentRoom, this);
            sendMessage("SERVER: " + targetName + " is now an admin.");
        }

        private void kickUser(String targetName, boolean ban) {
            ClientHandler t = findClient(targetName);
            if (t == null) { sendMessage("SERVER: User '" + targetName + "' not found."); return; }
            if (ban) {
                bannedNames.add(targetName.toLowerCase());
                bannedIPs.add(t.socket.getInetAddress().getHostAddress());
                t.sendMessage("SERVER: You have been BANNED!");
                broadcastToRoom("*** " + targetName + " was BANNED by admin ***", t.currentRoom, null);
            } else {
                t.sendMessage("SERVER: You have been KICKED!");
                broadcastToRoom("*** " + targetName + " was KICKED by admin ***", t.currentRoom, null);
            }
            try { t.socket.close(); } catch (IOException ignored) {}
            sendMessage("SERVER: " + targetName + (ban ? " banned." : " kicked."));
        }

        private void sendHelp() {
            sendMessage("────── Commands ─────────────────────────────────────");
            sendMessage("  /join <room>          Join or create a room        ");
            sendMessage("  /msg  <user> <text>   Private message              ");
            sendMessage("  /file <user> <path>   Send a file                  ");
            sendMessage("  /users                Show online users            ");
            sendMessage("  /rooms                Show active rooms            ");
            sendMessage("  /emojis               Show emoji list              ");
            sendMessage("  /quit                 Disconnect                   ");
            if (isAdmin) {
            sendMessage("  /kick <user>          [ADMIN] Kick user            ");
            sendMessage("  /ban  <user>          [ADMIN] Ban user             ");
            sendMessage("  /makeadmin <user>     [ADMIN] Make user admin      ");
            }
            sendMessage("─────────────────────────────────────────────────────");
        }

        private void showUsers() {
            sendMessage("SERVER: Online users (" + getAllClients().size() + "):");
            for (ClientHandler c : getAllClients())
                sendMessage("  - " + c.color + c.username + RESET + (c.isAdmin ? " [ADMIN]" : "") + " [" + c.currentRoom + "]");
        }

        private void showRooms() {
            sendMessage("SERVER: Active rooms:");
            for (Map.Entry<String, CopyOnWriteArrayList<ClientHandler>> e : getRooms().entrySet())
                sendMessage("  - [" + e.getKey() + "]  " + e.getValue().size() + " user(s)");
        }

        private void showEmojis() {
            sendMessage("────── Emoji Shortcuts ─────────────────────");
            sendMessage("  :smile: \uD83D\uDE0A   :laugh: \uD83D\uDE02   :heart: \u2764\uFE0F");
            sendMessage("  :fire:  \uD83D\uDD25   :thumbs:\uD83D\uDC4D   :sad:   \uD83D\uDE22");
            sendMessage("  :angry: \uD83D\uDE20   :wave:  \uD83D\uDC4B   :star:  \u2B50");
            sendMessage("  :check: \u2705   :x:     \u274C   :party: \uD83C\uDF89");
            sendMessage("────────────────────────────────────────────");
        }

        private void disconnect() {
            try {
                removeClient(this);
                if (currentRoom != null && username != null)
                    broadcastToRoom("*** " + color + username + RESET + " left ***", currentRoom, this);
                if (!socket.isClosed()) socket.close();
                if (username != null) System.out.println("  [-] " + username + " disconnected.");
            } catch (IOException ignored) {}
        }

        public void   sendMessage(String msg) { if (out != null) out.println(msg); }
        public String getUsername()           { return username; }
        public String getRoom()               { return currentRoom; }
        public void   setRoom(String r)       { this.currentRoom = r; }
        public Socket getSocket()             { return socket; }
    }
}
