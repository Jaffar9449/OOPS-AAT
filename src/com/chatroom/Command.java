package com.chatroom;

/**
 * Abstract base class representing a chat command (such as /users, /msg, /quit).
 * Subclasses provide concrete implementations for each command.
 *
 * OOP Concept: Abstraction (Defines common contract without implementation details)
 */
public abstract class Command {

    /**
     * Executes the command on behalf of the sending client.
     *
     * @param sender the ClientHandler that issued the command
     * @param server reference to the ChatServer managing online users
     * @param args   whitespace-split command tokens, where args[0] is the command name
     */
    public abstract void execute(ClientHandler sender, ChatServer server, String[] args);

    /**
     * Returns the command trigger string (e.g., "/users", "/msg", "/quit").
     *
     * @return the command name including the leading slash
     */
    public abstract String getName();
}
