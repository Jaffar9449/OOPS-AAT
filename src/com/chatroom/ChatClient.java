package com.chatroom;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Java Swing client application for the Multi-Client IPC Chat Room.
 * Each ChatClient runs in its own JVM process and exchanges serialized Message
 * objects with ChatServer over a TCP socket on port 5000.
 *
 * OOP Concepts:
 * - Inheritance: Extends javax.swing.JFrame for the desktop GUI window.
 * - Multithreading: Uses the Swing UI/Event Dispatch Thread for sending messages
 *                   and a separate listener Thread for receiving incoming messages.
 * - Serialization: Sends and receives Message objects over ObjectStreams.
 * - Collections: Uses Map<String, Color> to assign distinct colors to each user.
 * - Exception Handling: Handles connection failures and unexpected disconnects cleanly.
 */
public class ChatClient extends JFrame {

    private static final String PUBLIC_OPTION = "Public (Everyone)";
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    // Distinct, readable colors assigned to users as they appear in chat
    private static final Color[] USER_COLORS = {
            new Color(37, 99, 235),   // Blue
            new Color(5, 150, 105),   // Emerald
            new Color(217, 119, 6),   // Amber
            new Color(220, 38, 38),   // Red
            new Color(124, 58, 237),  // Violet
            new Color(8, 145, 178),   // Teal
            new Color(219, 39, 119),  // Rose
            new Color(79, 70, 229)    // Indigo
    };

    private static final Color BG_WINDOW = new Color(245, 247, 250);
    private static final Color BG_HEADER = new Color(255, 255, 255);
    private static final Color COLOR_TIME = new Color(130, 140, 155);
    private static final Color COLOR_SYSTEM = new Color(100, 116, 139);
    private static final Color COLOR_PRIVATE_BADGE = new Color(147, 51, 234);
    private static final Color COLOR_TEXT = new Color(30, 41, 59);
    private static final Color COLOR_ONLINE = new Color(22, 163, 74);
    private static final Color COLOR_OFFLINE = new Color(185, 28, 28);

    private final String username;
    private final String serverHost;
    private final int serverPort;

    // Collections: Maps each username to a distinct display color
    private final Map<String, Color> userColorMap = new HashMap<>();

    private JTextPane chatPane;
    private StyledDocument chatDoc;
    private JTextField inputField;
    private JButton sendButton;
    private JButton usersButton;
    private JButton quitButton;
    private JLabel userLabel;
    private JComboBox<String> recipientDropdown;

    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private final Object writeLock = new Object();

    private volatile boolean connected = false;
    private volatile boolean userQuit = false;
    private volatile String lastServerMessage = "";

    /**
     * Constructs the Swing chat window for the given user and server host.
     *
     * @param username   chat display name
     * @param serverHost hostname or IP of the ChatServer (default "localhost")
     */
    public ChatClient(String username, String serverHost) {
        this(username, serverHost, ChatServer.PORT);
    }

    /**
     * Constructs the Swing chat window for the given user, server host, and port.
     *
     * @param username   chat display name
     * @param serverHost hostname or IP of the ChatServer (default "localhost")
     * @param serverPort TCP port of the ChatServer (default ChatServer.PORT)
     */
    public ChatClient(String username, String serverHost, int serverPort) {
        this.username = username;
        this.serverHost = serverHost;
        this.serverPort = serverPort;
        initUI();
    }

    /**
     * Initializes the Swing UI components with color-coded chat output,
     * header action buttons, and a recipient dropdown for public/private messaging.
     */
    private void initUI() {
        setTitle("Chat Room - " + username);
        setSize(680, 480);
        setMinimumSize(new Dimension(540, 360));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);

        // Top header bar: status label on the left, quick action buttons on the right
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(BG_HEADER);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(226, 232, 240)),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));

        userLabel = new JLabel("● Connecting to " + serverHost + ":" + serverPort + "...");
        userLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        userLabel.setForeground(COLOR_SYSTEM);

        usersButton = new JButton("Users");
        usersButton.setToolTipText("Show online users (/users)");
        quitButton = new JButton("Quit");
        quitButton.setToolTipText("Leave chat room (/quit)");

        JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        headerActions.setOpaque(false);
        headerActions.add(usersButton);
        headerActions.add(quitButton);

        headerPanel.add(userLabel, BorderLayout.WEST);
        headerPanel.add(headerActions, BorderLayout.EAST);

        // Center non-editable JTextPane inside a JScrollPane for color-coded messages
        chatPane = new JTextPane();
        chatPane.setEditable(false);
        chatPane.setBackground(Color.WHITE);
        chatPane.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        chatPane.setFont(new Font("SansSerif", Font.PLAIN, 13));
        chatDoc = chatPane.getStyledDocument();

        JScrollPane scrollPane = new JScrollPane(chatPane);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));

        JPanel centerWrapper = new JPanel(new BorderLayout());
        centerWrapper.setBackground(BG_WINDOW);
        centerWrapper.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        centerWrapper.add(scrollPane, BorderLayout.CENTER);

        // Bottom bar: recipient dropdown (Public or specific user) + message field + Send button
        recipientDropdown = new JComboBox<>(new String[]{PUBLIC_OPTION});
        recipientDropdown.setToolTipText("Choose Public (Everyone) or a user for a private message");
        recipientDropdown.setPreferredSize(new Dimension(165, 30));

        JPanel targetPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        targetPanel.setOpaque(false);
        JLabel toLabel = new JLabel("To:");
        toLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        toLabel.setForeground(COLOR_TEXT);
        targetPanel.add(toLabel);
        targetPanel.add(recipientDropdown);

        inputField = new JTextField();
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 13));

        sendButton = new JButton("Send");
        sendButton.setFont(new Font("SansSerif", Font.BOLD, 13));

        JPanel bottomPanel = new JPanel(new BorderLayout(8, 0));
        bottomPanel.setBackground(BG_WINDOW);
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(4, 12, 12, 12));
        bottomPanel.add(targetPanel, BorderLayout.WEST);
        bottomPanel.add(inputField, BorderLayout.CENTER);
        bottomPanel.add(sendButton, BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(headerPanel, BorderLayout.NORTH);
        add(centerWrapper, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);

        // UI Thread action listeners
        inputField.addActionListener(e -> sendMessageFromInput());
        sendButton.addActionListener(e -> sendMessageFromInput());
        usersButton.addActionListener(e -> sendDirectCommand("/users"));
        quitButton.addActionListener(e -> {
            sendDirectCommand("/quit");
            userQuit = true;
        });

        // Graceful shutdown when clicking the window's close button
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdownClient();
                dispose();
                System.exit(0);
            }
        });
    }

    /**
     * Opens a TCP socket connection to ChatServer, sets up ObjectStreams,
     * sends the initial username handshake, and starts the background listener thread.
     *
     * @return true if connected successfully, false if connection failed
     */
    public boolean connect() {
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(serverHost, serverPort), CONNECT_TIMEOUT_MS);

            // Flush ObjectOutputStream header before creating ObjectInputStream
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
            connected = true;

            // Send initial serialized Message carrying the username for server validation
            sendSerializedMessage(new Message(username, "JOIN", Message.MessageType.SYSTEM));

            // Multithreading: Separate listener thread reads incoming Message objects
            Thread listenerThread = new Thread(new ServerListener(), "ServerListener-" + username);
            listenerThread.setDaemon(true);
            listenerThread.start();

            return true;
        } catch (IOException e) {
            closeResources();
            String errorMsg = "Could not connect to server at " + serverHost + ":" + serverPort
                    + ".\nPlease verify that ChatServer is running and reachable on port " + serverPort
                    + ".\nDetails: " + e.getMessage();
            Runnable showDialog = () -> JOptionPane.showMessageDialog(
                    this,
                    errorMsg,
                    "Connection Refused",
                    JOptionPane.ERROR_MESSAGE
            );
            if (SwingUtilities.isEventDispatchThread()) {
                showDialog.run();
            } else {
                try {
                    SwingUtilities.invokeAndWait(showDialog);
                } catch (Exception ignored) {
                }
            }
            return false;
        }
    }

    /**
     * Connects to the server off the Swing EDT so the chat window stays responsive
     * and never freezes while waiting on TCP connection/timeout.
     */
    private void connectAsync() {
        setControlsEnabled(false);
        Thread connectThread = new Thread(() -> {
            boolean ok = connect();
            SwingUtilities.invokeLater(() -> {
                if (ok) {
                    userLabel.setForeground(COLOR_ONLINE);
                    userLabel.setText("● Logged in as: " + username + "  (" + serverHost + ":" + serverPort + ")");
                    setControlsEnabled(true);
                    bringWindowToFront(this);
                    inputField.requestFocusInWindow();
                } else {
                    dispose();
                    System.exit(1);
                }
            });
        }, "ServerConnect-" + username);
        connectThread.setDaemon(true);
        connectThread.start();
    }

    /**
     * Reads text from the JTextField on the Swing UI thread and sends it either as
     * a PUBLIC broadcast, a PRIVATE message (based on dropdown selection), or a slash command.
     */
    private void sendMessageFromInput() {
        String text = inputField.getText().trim();
        if (text.isEmpty() || !connected) {
            return;
        }

        inputField.setText("");

        // If user selected a specific recipient in the dropdown and didn't type a "/" command,
        // automatically route it through the server's /msg command handler.
        String selectedTarget = (String) recipientDropdown.getSelectedItem();
        if (!text.startsWith("/") && selectedTarget != null && !PUBLIC_OPTION.equals(selectedTarget)) {
            text = "/msg " + selectedTarget + " " + text;
        }

        sendTextPayload(text);
    }

    /**
     * Sends a slash command (triggered by header buttons like Users or Quit).
     */
    private void sendDirectCommand(String commandText) {
        if (!connected) {
            return;
        }
        sendTextPayload(commandText);
    }

    private void sendTextPayload(String text) {
        if (text.equalsIgnoreCase("/quit")) {
            userQuit = true;
        }

        Message.MessageType type = text.startsWith("/")
                ? Message.MessageType.COMMAND
                : Message.MessageType.PUBLIC;

        Message message = new Message(username, text, type);
        try {
            sendSerializedMessage(message);
        } catch (IOException e) {
            handleConnectionLost("Failed to send message: " + e.getMessage());
        }
    }

    private void sendSerializedMessage(Message message) throws IOException {
        synchronized (writeLock) {
            if (out == null || !connected) {
                throw new IOException("Not connected to server.");
            }
            out.writeObject(message);
            out.flush();
            out.reset();
        }
    }

    /**
     * Returns a consistent, distinct Color for each sender username.
     */
    private Color getColorForUser(String user) {
        return userColorMap.computeIfAbsent(user,
                u -> USER_COLORS[userColorMap.size() % USER_COLORS.length]);
    }

    /**
     * Appends a color-coded Message to the JTextPane safely on the Swing EDT.
     */
    private void appendStyledMessage(Message msg) {
        SwingUtilities.invokeLater(() -> {
            String timePart = "[" + msg.getTimestamp().format(TIME_FORMATTER) + "] ";
            try {
                if (msg.getType() == Message.MessageType.SYSTEM) {
                    appendText(timePart + msg.getSender() + ": " + msg.getText() + "\n",
                            COLOR_SYSTEM, false, true);
                } else if (msg.getType() == Message.MessageType.PRIVATE) {
                    Color senderColor = getColorForUser(msg.getSender());
                    appendText(timePart, COLOR_TIME, false, false);
                    appendText("[Private -> " + msg.getRecipient() + "] ",
                            COLOR_PRIVATE_BADGE, true, false);
                    appendText(msg.getSender() + ": ", senderColor, true, false);
                    appendText(msg.getText() + "\n", COLOR_TEXT, false, true);
                } else {
                    Color senderColor = getColorForUser(msg.getSender());
                    appendText(timePart, COLOR_TIME, false, false);
                    appendText(msg.getSender() + ": ", senderColor, true, false);
                    appendText(msg.getText() + "\n", COLOR_TEXT, false, false);
                }
                chatPane.setCaretPosition(chatDoc.getLength());
            } catch (BadLocationException ignored) {
            }
        });
    }

    private void appendText(String text, Color color, boolean bold, boolean italic)
            throws BadLocationException {
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setForeground(attrs, color);
        StyleConstants.setBold(attrs, bold);
        StyleConstants.setItalic(attrs, italic);
        chatDoc.insertString(chatDoc.getLength(), text, attrs);
    }

    /**
     * Updates the recipient JComboBox with "Public (Everyone)" and all other online users.
     */
    private void updateRecipientDropdown(String userCsv) {
        SwingUtilities.invokeLater(() -> {
            String previousSelection = (String) recipientDropdown.getSelectedItem();
            DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
            model.addElement(PUBLIC_OPTION);

            if (userCsv != null && !userCsv.trim().isEmpty()) {
                for (String user : userCsv.split(",")) {
                    String trimmed = user.trim();
                    if (!trimmed.isEmpty() && !trimmed.equals(username)) {
                        model.addElement(trimmed);
                    }
                }
            }

            recipientDropdown.setModel(model);
            if (previousSelection != null && model.getIndexOf(previousSelection) >= 0) {
                recipientDropdown.setSelectedItem(previousSelection);
            } else {
                recipientDropdown.setSelectedItem(PUBLIC_OPTION);
            }
        });
    }

    /**
     * Disables chat input and informs the user when the connection is lost.
     */
    private void handleConnectionLost(String reason) {
        if (!connected) {
            return;
        }
        connected = false;
        closeResources();

        SwingUtilities.invokeLater(() -> {
            disableControls();
            try {
                appendText("[System] " + reason + "\n", COLOR_OFFLINE, true, false);
            } catch (BadLocationException ignored) {
            }
            if (!userQuit) {
                JOptionPane.showMessageDialog(
                        this,
                        reason,
                        "Connection Lost",
                        JOptionPane.WARNING_MESSAGE
                );
            }
        });
    }

    private void setControlsEnabled(boolean enabled) {
        inputField.setEnabled(enabled);
        sendButton.setEnabled(enabled);
        usersButton.setEnabled(enabled);
        quitButton.setEnabled(enabled);
        recipientDropdown.setEnabled(enabled);
    }

    private void disableControls() {
        setControlsEnabled(false);
        userLabel.setForeground(COLOR_OFFLINE);
        userLabel.setText("● Disconnected (" + username + ")");
    }

    private void shutdownClient() {
        if (connected && !userQuit) {
            userQuit = true;
            try {
                sendSerializedMessage(new Message(username, "/quit", Message.MessageType.COMMAND));
            } catch (IOException ignored) {
            }
        }
        connected = false;
        closeResources();
    }

    private void closeResources() {
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    /**
     * Background Runnable that continuously listens for serialized Message objects
     * from the server and updates the Swing UI via SwingUtilities.invokeLater.
     */
    private class ServerListener implements Runnable {
        @Override
        public void run() {
            try {
                while (connected) {
                    Object obj = in.readObject();
                    if (!(obj instanceof Message)) {
                        continue;
                    }

                    Message msg = (Message) obj;

                    // Server sends COMMAND messages carrying CSV online user list for dropdown sync
                    if (msg.getType() == Message.MessageType.COMMAND && "Server".equals(msg.getSender())) {
                        updateRecipientDropdown(msg.getText());
                        continue;
                    }

                    if (msg.getType() == Message.MessageType.SYSTEM) {
                        lastServerMessage = msg.getText();
                    }

                    appendStyledMessage(msg);
                }
            } catch (EOFException | SocketException e) {
                if (userQuit) {
                    connected = false;
                    closeResources();
                    SwingUtilities.invokeLater(() -> disableControls());
                } else if (lastServerMessage.contains("already taken")) {
                    handleConnectionLost(lastServerMessage);
                } else {
                    handleConnectionLost("Disconnected from the server.");
                }
            } catch (IOException | ClassNotFoundException e) {
                if (!userQuit) {
                    handleConnectionLost("Connection error: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Prompts the user for a valid username and server host via JOptionPane.
     *
     * @return a 2-element array [username, host], or null if the user cancelled
     */
    private static String[] promptLoginDetails() {
        while (true) {
            JTextField usernameField = new JTextField();
            JTextField hostField = new JTextField("localhost");

            JPanel panel = new JPanel(new GridLayout(2, 2, 8, 8));
            panel.add(new JLabel("Username:"));
            panel.add(usernameField);
            panel.add(new JLabel("Server Host:"));
            panel.add(hostField);

            int option = JOptionPane.showConfirmDialog(
                    null,
                    panel,
                    "Join Chat Room",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );

            if (option != JOptionPane.OK_OPTION) {
                return null;
            }

            String enteredUser = usernameField.getText().trim();
            String enteredHost = hostField.getText().trim();
            if (enteredHost.isEmpty()) {
                enteredHost = "localhost";
            }

            if (enteredUser.isEmpty() || enteredUser.contains(" ")) {
                JOptionPane.showMessageDialog(
                        null,
                        "Please enter a non-empty username without spaces.",
                        "Invalid Username",
                        JOptionPane.ERROR_MESSAGE
                );
                continue;
            }

            return new String[]{enteredUser, enteredHost};
        }
    }

    /**
     * Requests macOS/desktop foreground focus and brings the chat window above
     * any terminal or IDE window.
     */
    private static void bringAppToFront() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().requestForeground(true);
            }
        } catch (Exception ignored) {
        }
    }

    private static void bringWindowToFront(JFrame frame) {
        bringAppToFront();
        if ((frame.getExtendedState() & JFrame.ICONIFIED) != 0) {
            frame.setExtendedState(frame.getExtendedState() & ~JFrame.ICONIFIED);
        }
        frame.setAlwaysOnTop(true);
        frame.toFront();
        frame.requestFocus();
        frame.setAlwaysOnTop(false);
    }

    /**
     * Parses an optional ":port" suffix from an IPv4/hostname entry.
     */
    private static String[] parseHostAndPort(String rawHost) {
        String host = rawHost == null ? "" : rawHost.trim();
        if (host.isEmpty()) {
            return new String[]{"localhost", String.valueOf(ChatServer.PORT)};
        }
        int firstColon = host.indexOf(':');
        int lastColon = host.lastIndexOf(':');
        if (firstColon > 0 && firstColon == lastColon) {
            String hostPart = host.substring(0, firstColon).trim();
            String portPart = host.substring(firstColon + 1).trim();
            try {
                int parsedPort = Integer.parseInt(portPart);
                if (!hostPart.isEmpty() && parsedPort >= 1 && parsedPort <= 65535) {
                    return new String[]{hostPart, String.valueOf(parsedPort)};
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return new String[]{host, String.valueOf(ChatServer.PORT)};
    }

    /**
     * Entry point for each ChatClient JVM process.
     *
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            bringAppToFront();
            String[] details = promptLoginDetails();
            if (details == null) {
                System.exit(0);
                return;
            }

            String[] hostAndPort = parseHostAndPort(details[1]);
            int port = Integer.parseInt(hostAndPort[1]);
            ChatClient client = new ChatClient(details[0], hostAndPort[0], port);
            client.setVisible(true);
            bringWindowToFront(client);
            client.connectAsync();
        });
    }
}
