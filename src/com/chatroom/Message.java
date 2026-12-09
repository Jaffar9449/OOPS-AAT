package com.chatroom;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Represents an immutable chat message sent between ChatClient and ChatServer
 * processes over TCP sockets using Java Object Serialization (IPC).
 *
 * OOP Concepts:
 * - Encapsulation: All fields are private final with getter methods only (no setters).
 * - Serialization: Implements Serializable so objects can travel over ObjectStreams.
 */
public class Message implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * Categories of messages exchanged in the chat system.
     */
    public enum MessageType {
        PUBLIC,
        PRIVATE,
        SYSTEM,
        COMMAND
    }

    // Encapsulation: private final fields ensure immutability after creation
    private final String sender;
    private final String text;
    private final MessageType type;
    private final LocalDateTime timestamp;
    private final String recipient;

    /**
     * Creates a Message without a specific recipient (used for PUBLIC, SYSTEM, or COMMAND).
     *
     * @param sender username of the message sender (or "Server")
     * @param text   message body
     * @param type   category of the message
     */
    public Message(String sender, String text, MessageType type) {
        this(sender, text, type, null);
    }

    /**
     * Creates a Message with all details, automatically recording the current timestamp.
     *
     * @param sender    username of the sender
     * @param text      message body
     * @param type      category of the message
     * @param recipient target username for PRIVATE messages, or null otherwise
     */
    public Message(String sender, String text, MessageType type, String recipient) {
        this.sender = sender;
        this.text = text;
        this.type = type;
        this.recipient = recipient;
        this.timestamp = LocalDateTime.now();
    }

    public String getSender() {
        return sender;
    }

    public String getText() {
        return text;
    }

    public MessageType getType() {
        return type;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getRecipient() {
        return recipient;
    }

    /**
     * Formats the message as "[HH:mm] sender: text".
     *
     * @return human-readable formatted message string
     */
    @Override
    public String toString() {
        String timeStr = timestamp.format(TIME_FORMATTER);
        return String.format("[%s] %s: %s", timeStr, sender, text);
    }
}
