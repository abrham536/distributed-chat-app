import java.io.*;
import java.net.*;
import java.util.*;
import java.util.Base64;

/**
 * Distributed Chat System - Client
 * Features: Auto-reconnect, Auto-login, File send/receive, Emoji support
 *
 * Usage: java -cp bin ChatClient [host] [port] [username] [password]
 */
public class ChatClient {

    private static final String  DEFAULT_HOST       = "localhost";
    private static final int     DEFAULT_PORT       = 5000;
    private static final int     RECONNECT_DELAY_MS = 3000;
    private static final String  DOWNLOADS_DIR      = "received_files";

    private static final boolean[] connected       = { false };
    private static volatile boolean intentionalQuit = false;

    public static void main(String[] args) {
        String host     = (args.length > 0) ? args[0] : DEFAULT_HOST;
        int    port     = (args.length > 1) ? Integer.parseInt(args[1]) : DEFAULT_PORT;
        String autoName = (args.length > 2) ? args[2] : null;
        String autoPass = (args.length > 3) ? args[3] : null;     // only auto-send if provided

        System.out.println("\u2554\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2557");
        System.out.println("\u2551     Distributed Chat Client          \u2551");
        System.out.println("\u255A\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u2550\u255D");
        System.out.println("  Server : " + host + ":" + port);
        if (autoName != null) System.out.println("  User   : " + autoName);
        System.out.println("  Type /help after connecting for commands.");
        System.out.println();

        // Create downloads folder
        new File(DOWNLOADS_DIR).mkdirs();

        Scanner scanner = new Scanner(System.in);

        while (!intentionalQuit) {
            System.out.println("  Connecting...");
            try (Socket socket = new Socket(host, port)) {
                PrintWriter    out = new PrintWriter(socket.getOutputStream(), true);
                BufferedReader in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                System.out.println("  Connected!\n");
                connected[0] = true;

                // ── Reader thread ────────────────────────────────────────
                Thread reader = new Thread(() -> {
                    try {
                        String line;
                        while (connected[0] && (line = in.readLine()) != null) {

                            // Handle incoming file
                            if (line.startsWith("[FILE:")) {
                                receiveFile(line);
                                continue;
                            }

                            System.out.println(line);

                            // Auto-send password
                            if (line.contains("Enter server password") && autoPass != null) {
                                out.println(autoPass);
                            }
                            // Auto-send username
                            if (line.contains("Enter your username") && autoName != null) {
                                out.println(autoName);
                                System.out.println("  (Logged in as: " + autoName + ")");
                            }
                        }
                    } catch (IOException e) {
                        if (connected[0] && !intentionalQuit)
                            System.out.println("\n[!] Lost connection to server.");
                    } finally {
                        connected[0] = false;
                    }
                });
                reader.setDaemon(true);
                reader.start();

                // ── Keyboard input ───────────────────────────────────────
                while (connected[0] && scanner.hasNextLine()) {
                    String line = scanner.nextLine();
                    if (!connected[0]) break;

                    // Handle /file locally: encode file → send to server
                    if (line.startsWith("/file ")) {
                        String[] parts = line.split(" ", 3);
                        if (parts.length < 3) {
                            System.out.println("  Usage: /file <username> <filepath>");
                            continue;
                        }
                        sendFile(out, parts[1], parts[2]);
                        continue;
                    }

                    out.println(line);

                    if (line.equalsIgnoreCase("/quit") || line.equalsIgnoreCase("/exit")) {
                        intentionalQuit = true;
                        connected[0]    = false;
                        break;
                    }
                }

            } catch (ConnectException e) {
                if (!intentionalQuit) {
                    System.out.println("[!] Server not available. Retrying in " + (RECONNECT_DELAY_MS / 1000) + "s...");
                    sleep(RECONNECT_DELAY_MS);
                }
            } catch (IOException e) {
                if (!intentionalQuit) {
                    System.out.println("[!] Disconnected. Retrying in " + (RECONNECT_DELAY_MS / 1000) + "s...");
                    sleep(RECONNECT_DELAY_MS);
                }
            }
        }

        System.out.println("\nDisconnected. Goodbye!");
    }

    // ── Send a file: read → base64 → server ──────────────────────────────
    private static void sendFile(PrintWriter out, String targetUser, String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) { System.out.println("[!] File not found: " + filePath); return; }
            byte[] bytes   = java.nio.file.Files.readAllBytes(file.toPath());
            String encoded = Base64.getEncoder().encodeToString(bytes);
            out.println("/file " + targetUser + " " + file.getName() + ":" + encoded);
            System.out.println("  [FILE] Sent: " + file.getName() + " (" + bytes.length + " bytes) to " + targetUser);
        } catch (IOException e) {
            System.out.println("[!] Cannot read file: " + e.getMessage());
        }
    }

    // ── Receive a file: base64 → decode → save ───────────────────────────
    private static void receiveFile(String line) {
        // Format: [FILE:sender:filename:base64data]
        try {
            String inner = line.substring(6);                        // remove [FILE:
            if (inner.endsWith("]")) inner = inner.substring(0, inner.length() - 1);
            String[] parts = inner.split(":", 3);
            if (parts.length < 3) return;
            String sender   = parts[0];
            String filename = parts[1];
            byte[] data     = Base64.getDecoder().decode(parts[2]);
            String savePath = DOWNLOADS_DIR + File.separator + filename;
            java.nio.file.Files.write(java.nio.file.Paths.get(savePath), data);
            System.out.println("\n  [FILE] Received from " + sender + ": " + savePath + " (" + data.length + " bytes)");
        } catch (Exception e) {
            System.out.println("[!] File receive error: " + e.getMessage());
        }
    }

    private static void sleep(int ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
