package com.chatroom;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;

/**
 * Handles communication with a single connected ChatClient on its own server Thread.
 * Reads serialized Message objects from the client socket and dispatches them as
 * either public broadcasts or polymorphic Commands.
 *
 * OOP Concepts:
 * - Interface: Implements Runnable so instances can run inside a Thread.
 * - Serialization: Reads and writes Message objects over ObjectInputStream/ObjectOutputStream.
 * - Polymorphism: Calls command.execute(...) on a Command reference via CommandFactory.
 * - Exception Handling: Uses try-catch-finally and throws/handles DuplicateUsernameException.
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ChatServer server;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    private String username;
    private volatile boolean running = true;

    /**
     * Creates a new ClientHandler for an accepted client socket.
     *
     * @param socket connected TCP socket for this client
     * @param server reference to the central ChatServer
     */
    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    public String getUsername() {
        return username;
    }

    /**
     * Main lifecycle loop executed by the client's server Thread:
     * 1. Opens ObjectStreams and validates username (handles DuplicateUsernameException).
     * 2. Announces join and sends available commands help line.
     * 3. Continuously reads Message objects until disconnect or /quit.
     * 4. Cleans up streams, removes user from online map, and announces departure.
     */
    @Override
    public void run() {
        // Exception Handling: try-catch-finally guarantees cleanup on exit or error
        try {
            // IMPORTANT: Create and flush ObjectOutputStream BEFORE ObjectInputStream
            // so the stream header is sent immediately and neither side deadlocks.
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());

            // Step 1: Read initial handshake Message carrying the requested username
            Object firstObj = in.readObject();
            if (!(firstObj instanceof Message)) {
                return;
            }
            Message loginMsg = (Message) firstObj;
            String requestedUsername = (loginMsg.getSender() != null)
                    ? loginMsg.getSender().trim()
                    : "";

            // Validate and register username; throws DuplicateUsernameException if taken
            try {
                server.addClient(requestedUsername, this);
                this.username = requestedUsername;
            } catch (DuplicateUsernameException e) {
                System.err.println("[Server] Rejected client: " + e.getMessage());
                sendMessage(new Message("Server", e.getMessage(), Message.MessageType.SYSTEM));
                return;
            }

            // Step 2: Announce new user, show command help line, and sync user dropdowns
            server.broadcast(new Message(
                    "Server",
                    username + " joined the chat",
                    Message.MessageType.SYSTEM
            ));
            sendMessage(new Message(
                    "Server",
                    "Commands: /users, /msg, /quit",
                    Message.MessageType.SYSTEM
            ));
            server.broadcastUserList();

            // Step 3: Read and process incoming serialized Message objects
            while (running) {
                Object obj = in.readObject();
                if (!(obj instanceof Message)) {
                    continue;
                }

                Message incoming = (Message) obj;
                String text = incoming.getText();
                if (text == null || text.trim().isEmpty()) {
                    continue;
                }

                String trimmed = text.trim();
                if (trimmed.startsWith("/")) {
                    handleCommand(trimmed);
                } else {
                    // Re-wrap using verified server-side username before broadcasting
                    Message publicMsg = new Message(
                            this.username,
                            trimmed,
                            Message.MessageType.PUBLIC
                    );
                    server.broadcast(publicMsg);
                }
            }
        } catch (EOFException | SocketException e) {
            // Normal client disconnect or socket closed via /quit
            if (running && username != null) {
                System.out.println("[Server] Connection closed for " + username);
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("[Server Error] Client handler error ("
                    + (username != null ? username : "unknown") + "): " + e.getMessage());
        } finally {
            cleanup();
        }
    }

    /**
     * Parses a slash-command and executes it via CommandFactory (Polymorphism).
     */
    private void handleCommand(String commandLine) {
        String[] parts = commandLine.split("\\s+");
        String commandName = parts[0].toLowerCase();

        // Design Pattern (Factory) + Polymorphism:
        // ClientHandler does not know which concrete Command subclass is returned.
        Command command = CommandFactory.getCommand(commandName);
        if (command != null) {
            command.execute(this, server, parts);
        } else {
            sendMessage(new Message(
                    "Server",
                    "Unknown command '" + parts[0] + "'. Commands: /users, /msg, /quit",
                    Message.MessageType.SYSTEM
            ));
        }
    }

    /**
     * Sends a serialized Message object to this client in a thread-safe manner.
     *
     * @param message Message to transmit over the TCP socket
     */
    public synchronized void sendMessage(Message message) {
        if (out == null || socket.isClosed()) {
            return;
        }
        try {
            out.writeObject(message);
            out.flush();
            out.reset(); // Avoids caching old object references in long sessions
        } catch (IOException e) {
            System.err.println("[Server Error] Failed sending to "
                    + (username != null ? username : "client") + ": " + e.getMessage());
            disconnect();
        }
    }

    /**
     * Signals the read loop to stop and closes the underlying socket.
     */
    public void disconnect() {
        running = false;
        closeQuietly();
    }

    /**
     * Removes client from server, broadcasts departure if registered, and closes streams.
     */
    private void cleanup() {
        running = false;
        if (username != null) {
            server.removeClient(username);
            server.broadcast(new Message(
                    "Server",
                    username + " left the chat",
                    Message.MessageType.SYSTEM
            ));
            server.broadcastUserList();
        }
        closeQuietly();
    }

    private void closeQuietly() {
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
}
