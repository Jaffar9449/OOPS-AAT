package com.chatroom;

import java.util.List;

/**
 * Implements the "/users" command to display all currently online users
 * to the requesting client.
 *
 * OOP Concepts:
 * - Inheritance: Extends the abstract Command class.
 * - Polymorphism: Overrides execute() and getName().
 * - Collections: Receives a List<String> of online usernames from the server.
 */
public class UsersCommand extends Command {

    @Override
    public void execute(ClientHandler sender, ChatServer server, String[] args) {
        // Collections: List used to hold online usernames
        List<String> onlineUsers = server.getOnlineUsers();
        String userListText = "Online users (" + onlineUsers.size() + "): "
                + String.join(", ", onlineUsers);

        sender.sendMessage(new Message("Server", userListText, Message.MessageType.SYSTEM));
    }

    @Override
    public String getName() {
        return "/users";
    }
}
