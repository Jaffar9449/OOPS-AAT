package com.chatroom;

/**
 * Implements the "/quit" command to cleanly disconnect the client from the server.
 *
 * OOP Concepts:
 * - Inheritance: Extends the abstract Command class.
 * - Polymorphism: Overrides execute() and getName().
 */
public class QuitCommand extends Command {

    @Override
    public void execute(ClientHandler sender, ChatServer server, String[] args) {
        sender.sendMessage(new Message(
                "Server",
                "Disconnected from the chat room. Goodbye!",
                Message.MessageType.SYSTEM
        ));
        sender.disconnect();
    }

    @Override
    public String getName() {
        return "/quit";
    }
}
