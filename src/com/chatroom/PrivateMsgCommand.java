package com.chatroom;

import java.util.Arrays;

/**
 * Implements the "/msg <username> <text>" command for sending a private message
 * visible only to the intended recipient and the sender.
 *
 * OOP Concepts:
 * - Inheritance: Extends the abstract Command class.
 * - Polymorphism: Overrides execute() and getName().
 */
public class PrivateMsgCommand extends Command {

    @Override
    public void execute(ClientHandler sender, ChatServer server, String[] args) {
        // Validate syntax: /msg <username> <text>
        if (args.length < 3) {
            sender.sendMessage(new Message(
                    "Server",
                    "Usage: /msg <username> <text>",
                    Message.MessageType.SYSTEM
            ));
            return;
        }

        String recipient = args[1];
        String privateText = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

        if (!server.isUsernameTaken(recipient)) {
            sender.sendMessage(new Message(
                    "Server",
                    "User '" + recipient + "' is not online.",
                    Message.MessageType.SYSTEM
            ));
            return;
        }

        Message privateMsg = new Message(
                sender.getUsername(),
                privateText,
                Message.MessageType.PRIVATE,
                recipient
        );

        server.sendPrivate(privateMsg);
    }

    @Override
    public String getName() {
        return "/msg";
    }
}
