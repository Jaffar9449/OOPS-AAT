package com.chatroom;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Server-side file logger that appends every chat message and server event
 * to "chat_log.txt" with a timestamp.
 *
 * OOP Concepts & Design Patterns:
 * - Design Pattern (Singleton): Only one ChatLogger instance exists in the server JVM.
 * - File I/O: Uses BufferedWriter and FileWriter in append mode.
 * - Exception Handling: Uses try-with-resources to guarantee stream closure.
 * - Multithreading: Synchronized methods prevent interleaved writes from client threads.
 */
public class ChatLogger {

    private static final String LOG_FILE = "chat_log.txt";
    private static final DateTimeFormatter LOG_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Singleton instance
    private static ChatLogger instance;

    // Private constructor prevents external instantiation (Singleton pattern)
    private ChatLogger() {
    }

    /**
     * Returns the single shared ChatLogger instance.
     *
     * @return the singleton ChatLogger
     */
    public static synchronized ChatLogger getInstance() {
        if (instance == null) {
            instance = new ChatLogger();
        }
        return instance;
    }

    /**
     * Appends a serialized chat Message to chat_log.txt with timestamp and type.
     *
     * @param message the Message object to record
     */
    public synchronized void log(Message message) {
        if (message == null) {
            return;
        }

        String timeStr = message.getTimestamp().format(LOG_TIME_FORMATTER);
        String targetInfo = (message.getRecipient() != null)
                ? " -> " + message.getRecipient()
                : "";
        String line = String.format("[%s] [%s] %s%s: %s",
                timeStr,
                message.getType(),
                message.getSender(),
                targetInfo,
                message.getText());

        writeLine(line);
    }

    /**
     * Appends a plain server lifecycle event (e.g., startup, disconnect, error) to chat_log.txt.
     *
     * @param event description of the server event
     */
    public synchronized void logEvent(String event) {
        String timeStr = LocalDateTime.now().format(LOG_TIME_FORMATTER);
        String line = String.format("[%s] [SERVER_EVENT] %s", timeStr, event);
        writeLine(line);
    }

    /**
     * Helper method that opens the log file in append mode using try-with-resources.
     */
    private void writeLine(String line) {
        // Exception Handling: try-with-resources automatically closes BufferedWriter and FileWriter
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(LOG_FILE, true))) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            System.err.println("Failed to write to " + LOG_FILE + ": " + e.getMessage());
        }
    }
}
