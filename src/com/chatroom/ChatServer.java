package com.chatroom;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central TCP Socket Server for the Multi-Client Chat Room.
 * Runs as an independent JVM process and communicates with ChatClient processes
 * via serialized Message objects (Inter-Process Communication over TCP port 5000).
 *
 * OOP Concepts:
 * - Collections: ConcurrentHashMap<String, ClientHandler> for online users;
 *                ArrayList<String> returned by getOnlineUsers().
 * - Multithreading: Spawns one dedicated Thread per connected client;
 *                   uses synchronized broadcast() for thread-safe delivery.
 * - Exception Handling: Handles IOException and DuplicateUsernameException.
 */
public class ChatServer {

    public static final int PORT = 5000;

    // Collections: Thread-safe Map mapping username -> ClientHandler
    private final Map<String, ClientHandler> onlineUsers = new ConcurrentHashMap<>();

    // Design Pattern (Singleton): Shared server-side logger
    private final ChatLogger logger = ChatLogger.getInstance();

    /**
     * Starts the ServerSocket accept loop on port 5000.
     */
    public void start() {
        System.out.println("=========================================");
        System.out.println("  IPC Chat Server starting on port " + PORT);
        System.out.println("=========================================");
        logger.logEvent("ChatServer started on port " + PORT);

        // Exception Handling: try-with-resources ensures ServerSocket closes on shutdown
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("[Server] Waiting for client connections...");

            while (true) {
                // Blocks until a separate ChatClient JVM process connects via TCP
                Socket clientSocket = serverSocket.accept();
                System.out.println("[Server] Incoming TCP connection from "
                        + clientSocket.getRemoteSocketAddress());

                // Multithreading: Create a Runnable handler and run it in a new Thread
                ClientHandler handler = new ClientHandler(clientSocket, this);
                Thread clientThread = new Thread(handler);
                clientThread.start();
            }
        } catch (IOException e) {
            System.err.println("[Server Error] ServerSocket failure: " + e.getMessage());
            logger.logEvent("ServerSocket error: " + e.getMessage());
        }
    }

    /**
     * Registers a new user atomically, throwing DuplicateUsernameException if taken.
     *
     * @param username desired username
     * @param handler  handler managing this client's socket
     * @throws DuplicateUsernameException if the username is already online
     */
    public void addClient(String username, ClientHandler handler) throws DuplicateUsernameException {
        if (username == null || username.trim().isEmpty()) {
            throw new DuplicateUsernameException("Username cannot be empty.");
        }
        if (onlineUsers.putIfAbsent(username, handler) != null) {
            throw new DuplicateUsernameException(
                    "Username '" + username + "' is already taken. Please choose another name.");
        }
        System.out.println("[Server] User joined: " + username
                + " (Online: " + onlineUsers.size() + ")");
    }

    /**
     * Checks whether a username is currently active in the chat room.
     *
     * @param username username to check
     * @return true if the user is online, false otherwise
     */
    public boolean isUsernameTaken(String username) {
        return username != null && onlineUsers.containsKey(username);
    }

    /**
     * Removes a disconnected user from the online users map.
     *
     * @param username username to remove
     */
    public void removeClient(String username) {
        if (username != null && onlineUsers.remove(username) != null) {
            System.out.println("[Server] User left: " + username
                    + " (Online: " + onlineUsers.size() + ")");
        }
    }

    /**
     * Returns a sorted List of all currently online usernames.
     *
     * @return List of active usernames
     */
    public List<String> getOnlineUsers() {
        // Collections: Build a List snapshot from Map keys
        List<String> users = new ArrayList<>(onlineUsers.keySet());
        Collections.sort(users);
        return users;
    }

    /**
     * Thread-safe broadcast that sends a Message to every connected client
     * and records it in the server chat log.
     *
     * @param message the Message object to broadcast
     */
    // Multithreading: synchronized ensures messages are ordered and not interleaved
    public synchronized void broadcast(Message message) {
        logger.log(message);
        for (ClientHandler client : onlineUsers.values()) {
            client.sendMessage(message);
        }
    }

    /**
     * Sends a PRIVATE message only to the target recipient and back to the sender.
     *
     * @param message the PRIVATE Message object containing sender and recipient
     */
    public synchronized void sendPrivate(Message message) {
        logger.log(message);

        ClientHandler recipientHandler = onlineUsers.get(message.getRecipient());
        ClientHandler senderHandler = onlineUsers.get(message.getSender());

        if (recipientHandler != null) {
            recipientHandler.sendMessage(message);
        }
        if (senderHandler != null && senderHandler != recipientHandler) {
            senderHandler.sendMessage(message);
        }
    }

    /**
     * Pushes the sorted list of online usernames to all connected clients
     * so their recipient dropdown stays in sync when users join or leave.
     */
    public synchronized void broadcastUserList() {
        String userCsv = String.join(",", getOnlineUsers());
        Message userListMsg = new Message("Server", userCsv, Message.MessageType.COMMAND);
        for (ClientHandler client : onlineUsers.values()) {
            client.sendMessage(userListMsg);
        }
    }

    /**
     * Entry point for the ChatServer JVM process.
     *
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        ChatServer server = new ChatServer();
        server.start();
    }
}
