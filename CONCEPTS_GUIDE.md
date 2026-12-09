# How This Program Works — Concept-by-Concept Study Guide

This guide explains every major concept used in the **Multi-Client Chat Room** project and points directly to the exact classes and methods where each concept lives. Use it to understand the program end to end and prepare for your viva.

---

## 1. The Big Picture: Life of a Message

Imagine `ChatServer` is running in Terminal 1, **Alice** is running `ChatClient` in Terminal 2, and **Bob** is running `ChatClient` in Terminal 3.
These are **3 separate programs (3 separate OS processes / JVMs)** — they do **not** share variables or memory.

Here is what happens when Alice types `"Hello Bob!"` and presses **Enter**:

```text
1. [Alice JVM - Swing UI Thread]
   Alice presses Enter -> sendMessageFromInput() creates:
   new Message("Alice", "Hello Bob!", MessageType.PUBLIC)

2. [Alice JVM -> OS Network Stack]
   ObjectOutputStream converts the Message object into bytes (Serialization)
   and sends those bytes over Alice's TCP Socket to localhost:5000.

3. [Server JVM - Alice's ClientHandler Thread]
   in.readObject() reads the bytes and reconstructs the Message object (Deserialization).
   Text does not start with "/" -> calls server.broadcast(publicMsg).

4. [Server JVM - ChatServer.broadcast()] (synchronized)
   a) ChatLogger.getInstance().log(message) appends the line to chat_log.txt.
   b) Loops over onlineUsers.values() (Alice and Bob) and calls client.sendMessage(message).

5. [Bob JVM - ServerListener Background Thread]
   in.readObject() receives the Message object from the TCP socket.
   Calls appendStyledMessage(msg) -> SwingUtilities.invokeLater(...) updates the JTextPane
   on Bob's Swing UI thread using Alice's assigned color.
```

---

## 2. Inter-Process Communication (IPC) & TCP Sockets

- **What IPC means here:** Normally, two Java classes in the same program share memory (heap). Here, `ChatServer` and each `ChatClient` are launched with separate `java` commands, so each runs in its own **JVM process** with isolated memory. To talk to each other, they send serialized objects over a TCP connection.
- **How TCP connection setup works:**
  1. `ChatServer` creates `new ServerSocket(5000)` and waits inside `serverSocket.accept()`.
  2. Each `ChatClient` calls `new Socket(serverHost, 5000)`.
  3. When a client connects, `accept()` returns a dedicated `Socket` representing that specific client's two-way pipe.
  4. `ChatServer` immediately goes back to `accept()` to wait for the next client, while a new `Thread` handles the client that just connected.
- **Why `ObjectOutputStream` comes before `ObjectInputStream`:**
  In `ClientHandler.java` and `ChatClient.java`, both sides create and `flush()` `ObjectOutputStream` **before** creating `ObjectInputStream`. `ObjectInputStream` blocks waiting for a stream header from the other side — if both sides created `ObjectInputStream` first, both would freeze forever (deadlock).

---

## 3. Object Serialization (`Message.java`)

- `Message` implements `java.io.Serializable`, which lets Java's `ObjectOutputStream` convert the object's fields (`sender`, `text`, `type`, `timestamp`, `recipient`) into a byte stream and reconstruct an identical object in the receiving JVM.
- `serialVersionUID = 1L` acts as a version number so sender and receiver agree the class layout matches.
- **Four `MessageType` values** drive all behavior in the app:
  - `PUBLIC`: Normal chat message sent to everyone.
  - `PRIVATE`: Direct message sent only to `recipient` and `sender`.
  - `SYSTEM`: Server announcements (`"Alice joined the chat"`, error messages, `/users` output).
  - `COMMAND`:
    - Client → Server: slash commands (`/users`, `/msg`, `/quit`).
    - Server → Client: live CSV list of online users (`"Alice,Bob"`) so the UI dropdown updates automatically.

---

## 4. Multithreading & Synchronization

Why is this program multithreaded on **both** the server and the client?

### On the Server (`ChatServer.java` + `ClientHandler.java`)
- `in.readObject()` is a **blocking call** — the thread pauses until that client sends something.
- If the server used only one thread, while waiting for Alice to type, Bob and Charlie would be frozen.
- Solution: `ChatServer` creates **one `Thread` per client**, each running a `ClientHandler` (`implements Runnable`).

### On the Client (`ChatClient.java`)
- **Thread 1 — Swing Event Dispatch Thread (EDT):** Draws the window, handles button clicks (`Send`, `Users`, `Quit`), and sends messages when you press Enter.
- **Thread 2 — `ServerListener` (daemon `Thread`):** Continuously loops on `in.readObject()` waiting for incoming messages from the server.
- Because Swing components (`JTextPane`, `JComboBox`) are **not thread-safe**, `ServerListener` never edits the UI directly — it wraps UI updates inside `SwingUtilities.invokeLater(...)`, which hands the work safely to the EDT.

### Why `synchronized` and `volatile` Are Used
- `ChatServer.broadcast(Message)` and `sendPrivate(Message)` are `synchronized` so two client threads cannot interleave broadcasts out of order.
- `ClientHandler.sendMessage(Message)` is `synchronized` so two threads never write bytes into the same `ObjectOutputStream` at the same time (which would corrupt the stream).
- `ChatLogger.log(...)` is `synchronized` so two client threads don't scramble lines inside `chat_log.txt`.
- `running` (`ClientHandler`) and `connected` / `userQuit` (`ChatClient`) are marked `volatile` so changes made by one thread (like disconnecting) are immediately visible to the other thread.

---

## 5. Object-Oriented Programming (OOP) Concepts

### 1. Encapsulation (`Message.java`)
All fields (`sender`, `text`, `type`, `timestamp`, `recipient`) are `private final`, and there are **only getter methods** (no setters). Once a `Message` is created, nobody can tamper with its sender, timestamp, or text.

### 2. Abstraction (`Command.java`)
`Command` is an `abstract class` defining *what* every command must do (`execute(ClientHandler sender, ChatServer server, String[] args)` and `getName()`), without caring *how* each specific command works.

### 3. Inheritance (`UsersCommand`, `PrivateMsgCommand`, `QuitCommand`, `ChatClient`)
- `UsersCommand`, `PrivateMsgCommand`, and `QuitCommand` all `extend Command`, inheriting a common contract.
- `ChatClient extends JFrame`, inheriting all desktop window capabilities from Swing.

### 4. Polymorphism (`ClientHandler.java` + `CommandFactory.java`)
When a user sends `/users`, `/msg`, or `/quit`, `ClientHandler` asks `CommandFactory.getCommand(commandName)` for a `Command` reference and calls:
```java
command.execute(this, server, parts);
```
`ClientHandler` has **no `if/else` chain** checking which command it is — Java dynamically runs the right subclass's `execute()` method at runtime.

### 5. Interface (`ClientHandler.java`)
`ClientHandler implements Runnable` (and `Message implements Serializable`). Because Java supports single class inheritance (`extends`), interfaces let `ClientHandler` promise it has a `run()` method so `new Thread(handler)` can execute it.

---

## 6. Design Patterns

### Factory Pattern (`CommandFactory.java`)
Instead of `ClientHandler` doing `new UsersCommand()`, `new PrivateMsgCommand()`, etc., `CommandFactory` stores a `Map<String, Command>` and exposes `CommandFactory.getCommand(name)`. Adding a new command (for example `/clear` or `/help`) only requires writing a new `Command` subclass and registering one line in `CommandFactory`.

### Singleton Pattern (`ChatLogger.java`)
Every client thread on the server needs to write to the same `chat_log.txt` file. `ChatLogger` ensures only **one** logger object exists across the whole server JVM by:
1. Making the constructor `private` (so nobody can call `new ChatLogger()`).
2. Storing `private static ChatLogger instance`.
3. Providing `public static synchronized ChatLogger getInstance()`.

---

## 7. Collections Framework

- **`ConcurrentHashMap<String, ClientHandler>` (`ChatServer.onlineUsers`):** Maps each online username to its `ClientHandler`. Chosen over `HashMap` because multiple client threads read, insert (`putIfAbsent`), and remove users concurrently.
- **`HashMap<String, Command>` (`CommandFactory.COMMANDS`):** Maps `"/users"`, `"/msg"`, `"/quit"` to their `Command` objects for instant $O(1)$ lookup.
- **`ArrayList<String>` (`ChatServer.getOnlineUsers()`):** Returns a sorted snapshot `List<String>` of online usernames.
- **`HashMap<String, Color>` (`ChatClient.userColorMap`):** Remembers which display color was assigned to each username.

---

## 8. Exception Handling & File I/O

- **Custom Checked Exception (`DuplicateUsernameException.java`):** Extends `Exception` (not `RuntimeException`), so the compiler forces `ClientHandler` to explicitly catch it when `server.addClient(...)` finds the username already exists in `onlineUsers`.
- **`try-catch-finally` (`ClientHandler.run()`):** Even if a client crashes or closes the window without `/quit`, `EOFException` or `SocketException` is caught and the `finally` block **always** runs `cleanup()` to remove the user from `onlineUsers`, broadcast `"X left the chat"`, update everyone's dropdown, and close the socket.
- **`try-with-resources` (`ChatServer.java` & `ChatLogger.java`):**
  - `try (ServerSocket serverSocket = new ServerSocket(PORT))` guarantees the port is released on shutdown.
  - `try (BufferedWriter writer = new BufferedWriter(new FileWriter(LOG_FILE, true)))` opens `chat_log.txt` in **append mode** (`true`) and automatically closes the file stream after writing each line.

---

## 9. How the Swing UI & Private Message Dropdown Work (`ChatClient.java`)

- **Color-coded `JTextPane`:** Instead of plain text, `appendStyledMessage(Message msg)` uses `StyledDocument` and `SimpleAttributeSet` to style timestamps, bold user-colored names, italic gray `SYSTEM` notices, and purple `[Private -> recipient]` badges.
- **Live `To:` Dropdown (`JComboBox<String>`):**
  - Whenever a client joins or leaves, `ChatServer.broadcastUserList()` sends a `MessageType.COMMAND` message containing a comma-separated list of online users (e.g. `"Alice,Bob,Charlie"`).
  - `ChatClient`'s `ServerListener` intercepts this internal sync message (without printing it to chat) and refreshes the dropdown with `"Public (Everyone)"` plus every other online user.
  - When you select `"Bob"` in the dropdown and send `"Hey"`, `ChatClient` translates it into `"/msg Bob Hey"` so it reuses the exact same `PrivateMsgCommand` on the server!
