package com.chatroom;

/**
 * Custom checked exception thrown when a client attempts to join
 * with a username that is already in use by another connected client.
 *
 * OOP Concept: Exception Handling (Custom checked exception extending Exception)
 */
public class DuplicateUsernameException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new DuplicateUsernameException with a descriptive message.
     *
     * @param message explanation of the duplicate username error
     */
    public DuplicateUsernameException(String message) {
        super(message);
    }

    /**
     * Constructs a new DuplicateUsernameException with a message and root cause.
     *
     * @param message explanation of the error
     * @param cause   underlying exception cause
     */
    public DuplicateUsernameException(String message, Throwable cause) {
        super(message, cause);
    }
}
