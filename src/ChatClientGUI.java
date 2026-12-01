import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.Base64;
import java.util.regex.*;

/**
 * Distributed Chat System - Swing GUI Client
 * Connects to ChatServer with full support for rooms, PMs, emojis,
 * file sharing, ANSI-to-Swing colors, and admin commands.
 *
 * Usage: java -cp bin ChatClientGUI
 */
public class ChatClientGUI extends JFrame {

    private static final String DOWNLOADS_DIR = "received_files";
    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[([0-9;]*)m");

    private final JTextPane chatPane   = new JTextPane();
    private final StyledDocument doc   = chatPane.getStyledDocument();
    private final JTextField inputField = new JTextField();
    private final JLabel statusLabel   = new JLabel("Disconnected");

    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private volatile boolean connected = false;
    private String username = "";

    public ChatClientGUI() {
        super("Distributed Chat App");
        new File(DOWNLOADS_DIR).mkdirs();
        buildUI();
        setSize(760, 540);
        setMinimumSize(new Dimension(560, 400));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnectAndExit();
            }
        });
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 0));

        // ── Top bar ───────────────────────────────────────────────────────
        JPanel topBar = new JPanel(new BorderLayout(10, 0));
        topBar.setBackground(new Color(30, 41, 59));
        topBar.setBorder(new EmptyBorder(10, 14, 10, 14));

        statusLabel.setForeground(new Color(226, 232, 240));
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        topBar.add(statusLabel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(makeTopButton("Rooms",  e -> sendRaw("/rooms")));
        actions.add(makeTopButton("Users",  e -> sendRaw("/users")));
        actions.add(makeTopButton("Join Room", e -> promptJoinRoom()));
        actions.add(makeTopButton("PM",     e -> promptPrivateMessage()));
        actions.add(makeTopButton("Help",   e -> sendRaw("/help")));
        topBar.add(actions, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // ── Chat area ─────────────────────────────────────────────────────
        chatPane.setEditable(false);
        chatPane.setBackground(new Color(15, 23, 42));
        chatPane.setForeground(new Color(241, 245, 249));
        chatPane.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        chatPane.setBorder(new EmptyBorder(10, 12, 10, 12));

        JScrollPane scrollPane = new JScrollPane(chatPane);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        add(scrollPane, BorderLayout.CENTER);

        // ── Bottom input bar ──────────────────────────────────────────────
        JPanel bottomBar = new JPanel(new BorderLayout(8, 0));
        bottomBar.setBackground(new Color(30, 41, 59));
        bottomBar.setBorder(new EmptyBorder(10, 12, 10, 12));

        JButton fileBtn = makeActionButton("File", new Color(226, 232, 240));
        fileBtn.setForeground(Color.BLACK);
        fileBtn.setToolTipText("Send a file to a user");
        fileBtn.addActionListener(e -> promptSendFile());
        bottomBar.add(fileBtn, BorderLayout.WEST);

        inputField.setBackground(new Color(51, 65, 85));
        inputField.setForeground(Color.WHITE);
        inputField.setCaretColor(Color.WHITE);
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        inputField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(71, 85, 105)),
                new EmptyBorder(7, 10, 7, 10)
        ));
        inputField.addActionListener(e -> sendCurrentInput());
        bottomBar.add(inputField, BorderLayout.CENTER);

        JButton sendBtn = makeActionButton("Send", new Color(37, 99, 235));
        sendBtn.setForeground(Color.BLACK);
        sendBtn.addActionListener(e -> sendCurrentInput());
        bottomBar.add(sendBtn, BorderLayout.EAST);

        add(bottomBar, BorderLayout.SOUTH);
    }

    private JButton makeTopButton(String text, ActionListener al) {
        JButton btn = new JButton(text);
        btn.setFocusPainted(false);
        btn.setBackground(new Color(226, 232, 240));
        btn.setForeground(Color.BLACK);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setBorder(new EmptyBorder(5, 10, 5, 10));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(al);
        return btn;
    }

    private JButton makeActionButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFocusPainted(false);
        btn.setBackground(bg);
        btn.setForeground(Color.BLACK);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    // ── Login & Connect ───────────────────────────────────────────────────
    private void showLoginAndConnect() {
        JTextField hostField = new JTextField("localhost");
        JTextField portField = new JTextField("5000");
        JTextField userField = new JTextField();
        JPasswordField passField = new JPasswordField();

        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));
        panel.add(new JLabel("Server Host:"));     panel.add(hostField);
        panel.add(new JLabel("Port:"));            panel.add(portField);
        panel.add(new JLabel("Username:"));        panel.add(userField);
        panel.add(new JLabel("Server Password:")); panel.add(passField);

        int res = JOptionPane.showConfirmDialog(
                this, panel, "Connect to Distributed Chat",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE
        );
        if (res != JOptionPane.OK_OPTION) {
            System.exit(0);
            return;
        }

        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid port number.");
            showLoginAndConnect();
            return;
        }
        String user = userField.getText().trim();
        String pass = new String(passField.getPassword());

        connectToServer(host, port, user, pass);
    }

    private void connectToServer(String host, int port, String user, String pass) {
        appendSystem("Connecting to " + host + ":" + port + "...");
        new Thread(() -> {
            try {
                socket = new Socket(host, port);
                out = new PrintWriter(socket.getOutputStream(), true);
                in  = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                connected = true;
                username = user;

                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Connected: " + (user.isEmpty() ? "User" : user) + " (" + host + ":" + port + ")");
                    setTitle("Distributed Chat App — " + (user.isEmpty() ? "Client" : user));
                    inputField.requestFocusInWindow();
                });

                String line;
                while (connected && (line = in.readLine()) != null) {
                    if (line.startsWith("[FILE:")) {
                        receiveFile(line);
                        continue;
                    }
                    if (line.contains("Enter server password")) {
                        out.println(pass);
                        continue;
                    }
                    if (line.contains("Enter your username")) {
                        out.println(user);
                        continue;
                    }
                    final String msg = line;
                    SwingUtilities.invokeLater(() -> appendAnsiLine(msg));
                }

                if (connected) {
                    connected = false;
                    SwingUtilities.invokeLater(() -> {
                        statusLabel.setText("Disconnected");
                        appendSystem("[!] Disconnected from server.");
                    });
                }
            } catch (IOException ex) {
                connected = false;
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Connection failed");
                    JOptionPane.showMessageDialog(this,
                            "Could not connect to " + host + ":" + port + "\n" + ex.getMessage(),
                            "Connection Error", JOptionPane.ERROR_MESSAGE);
                    showLoginAndConnect();
                });
            }
        }, "ChatReader").start();
    }

    // ── Sending ───────────────────────────────────────────────────────────
    private void sendCurrentInput() {
        String text = inputField.getText().trim();
        if (text.isEmpty() || !connected) return;
        inputField.setText("");

        if (text.startsWith("/file ")) {
            String[] parts = text.split(" ", 3);
            if (parts.length < 3) {
                appendSystem("Usage: /file <username> <filepath>");
                return;
            }
            sendFile(parts[1], new File(parts[2]));
            return;
        }

        out.println(text);
        if (text.equalsIgnoreCase("/quit") || text.equalsIgnoreCase("/exit")) {
            disconnectAndExit();
        }
    }

    private void sendRaw(String cmd) {
        if (connected && out != null) out.println(cmd);
    }

    private void promptJoinRoom() {
        String room = JOptionPane.showInputDialog(this, "Enter room name (e.g. games):", "Join Room", JOptionPane.PLAIN_MESSAGE);
        if (room != null && !room.trim().isEmpty()) sendRaw("/join " + room.trim());
    }

    private void promptPrivateMessage() {
        JTextField toField  = new JTextField();
        JTextField msgField = new JTextField();
        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("To Username:")); p.add(toField);
        p.add(new JLabel("Message:"));     p.add(msgField);
        int res = JOptionPane.showConfirmDialog(this, p, "Private Message", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            String to  = toField.getText().trim();
            String msg = msgField.getText().trim();
            if (!to.isEmpty() && !msg.isEmpty()) sendRaw("/msg " + to + " " + msg);
        }
    }

    private void promptSendFile() {
        if (!connected) return;
        String target = JOptionPane.showInputDialog(this, "Send file to which username?", "Send File", JOptionPane.PLAIN_MESSAGE);
        if (target == null || target.trim().isEmpty()) return;

        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            sendFile(target.trim(), chooser.getSelectedFile());
        }
    }

    private void sendFile(String targetUser, File file) {
        if (!file.exists()) {
            appendSystem("[!] File not found: " + file.getAbsolutePath());
            return;
        }
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            String encoded = Base64.getEncoder().encodeToString(bytes);
            out.println("/file " + targetUser + " " + file.getName() + ":" + encoded);
            appendSystem("[FILE] Sent " + file.getName() + " (" + bytes.length + " bytes) to " + targetUser);
        } catch (IOException ex) {
            appendSystem("[!] Cannot read file: " + ex.getMessage());
        }
    }

    private void receiveFile(String line) {
        try {
            String inner = line.substring(6);
            if (inner.endsWith("]")) inner = inner.substring(0, inner.length() - 1);
            String[] parts = inner.split(":", 3);
            if (parts.length < 3) return;
            String sender   = parts[0];
            String filename = parts[1];
            byte[] data     = Base64.getDecoder().decode(parts[2]);
            Path savePath   = Paths.get(DOWNLOADS_DIR, filename);
            Files.write(savePath, data);
            SwingUtilities.invokeLater(() ->
                appendSystem("[FILE] Received from " + sender + ": " + savePath + " (" + data.length + " bytes)")
            );
        } catch (Exception ex) {
            SwingUtilities.invokeLater(() -> appendSystem("[!] File receive error: " + ex.getMessage()));
        }
    }

    // ── ANSI Color Rendering ──────────────────────────────────────────────
    private void appendSystem(String text) {
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setForeground(attrs, new Color(148, 163, 184));
        StyleConstants.setItalic(attrs, true);
        insertText(text + "\n", attrs);
    }

    private void appendAnsiLine(String line) {
        Matcher m = ANSI_PATTERN.matcher(line);
        int lastEnd = 0;
        Color currentColor = new Color(241, 245, 249);
        boolean bold = false;

        while (m.find()) {
            if (m.start() > lastEnd) {
                appendStyled(line.substring(lastEnd, m.start()), currentColor, bold);
            }
            String[] codes = m.group(1).split(";");
            for (String code : codes) {
                switch (code) {
                    case "0":  currentColor = new Color(241, 245, 249); bold = false; break;
                    case "1":  bold = true; break;
                    case "31": currentColor = new Color(248, 113, 113); break; // Red
                    case "32": currentColor = new Color(74, 222, 128);  break; // Green
                    case "33": currentColor = new Color(250, 204, 21);  break; // Yellow
                    case "34": currentColor = new Color(96, 165, 250);  break; // Blue
                    case "35": currentColor = new Color(232, 121, 249); break; // Magenta
                    case "36": currentColor = new Color(34, 211, 238);  break; // Cyan
                    default: break;
                }
            }
            lastEnd = m.end();
        }
        if (lastEnd < line.length()) {
            appendStyled(line.substring(lastEnd), currentColor, bold);
        }
        appendStyled("\n", new Color(241, 245, 249), false);
    }

    private void appendStyled(String text, Color color, boolean bold) {
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setForeground(attrs, color);
        StyleConstants.setBold(attrs, bold);
        insertText(text, attrs);
    }

    private void insertText(String text, AttributeSet attrs) {
        try {
            doc.insertString(doc.getLength(), text, attrs);
            chatPane.setCaretPosition(doc.getLength());
        } catch (BadLocationException ignored) {}
    }

    private void disconnectAndExit() {
        connected = false;
        try {
            if (out != null) out.println("/quit");
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
        dispose();
        System.exit(0);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            ChatClientGUI gui = new ChatClientGUI();
            gui.setVisible(true);
            gui.showLoginAndConnect();
        });
    }
}
