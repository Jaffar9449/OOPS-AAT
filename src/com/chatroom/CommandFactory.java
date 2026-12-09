package com.chatroom;

import java.util.HashMap;
import java.util.Map;

/**
 * Factory class that creates and maps chat command strings to their
 * corresponding Command subclass instances.
 *
 * OOP Concepts & Design Patterns:
 * - Design Pattern (Factory): Centralizes command lookup without exposing concrete classes.
 * - Collections: Uses a Map<String, Command> to store available commands.
 * - Polymorphism: Returns the abstract Command type so callers invoke execute() generically.
 */
public class CommandFactory {

    // Collections: Map storing command name -> Command implementation
    private static final Map<String, Command> COMMANDS = new HashMap<>();

    static {
        register(new UsersCommand());
        register(new PrivateMsgCommand());
        register(new QuitCommand());
    }

    private CommandFactory() {
        // Utility factory class; prevent instantiation
    }

    private static void register(Command command) {
        COMMANDS.put(command.getName().toLowerCase(), command);
    }

    /**
     * Returns the Command object matching the given command name.
     *
     * @param name command trigger (e.g., "/users", "/msg", "/quit")
     * @return the matching Command subclass instance, or null if unknown
     */
    public static Command getCommand(String name) {
        if (name == null) {
            return null;
        }
        return COMMANDS.get(name.toLowerCase());
    }
}
