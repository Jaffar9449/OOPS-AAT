# Multi-Client Chat Room (IPC with TCP Sockets)

A 3rd-semester Object-Oriented Programming (OOPS with Java) project demonstrating **Inter-Process Communication (IPC)** across separate Java Virtual Machine (JVM) processes using **TCP Sockets**, **Java Object Serialization**, **Multithreading**, **File I/O**, and a **Java Swing** desktop GUI — built strictly with the Java Standard Library (Java 11+).

> **New to the codebase?** Read [CONCEPTS_GUIDE.md](CONCEPTS_GUIDE.md) for a plain-English, step-by-step walkthrough of every concept and how the classes work together.

---

## Project Description

- **One `ChatServer` process** listens on TCP port `5000` and manages all connected users.
- **Multiple `ChatClient` processes** run in separate JVMs (each with its own isolated memory space) and present a Swing chat window.
- **IPC Mechanism:** Processes never share memory; instead, they exchange serialized `Message` objects over TCP sockets (`ObjectOutputStream` / `ObjectInputStream`).
- **Features:**
  - Public chat broadcast to all connected clients
  - Color-coded Swing chat log with a distinct color assigned to each user
  - Live **To:** recipient dropdown (`Public (Everyone)` or any online user) for effortless private messaging
  - Header quick-action buttons (**Users** and **Quit**) alongside slash commands
  - Real-time join and leave system notifications
  - Initial help line (`Commands: /users, /msg, /quit`) upon joining
  - `/users` — list all online users
  - `/msg <username> <text>` — private messaging visible only to the sender and recipient (or select a user in the dropdown)
  - `/quit` — clean disconnect
  - Duplicate username detection using a custom checked exception (`DuplicateUsernameException`)
  - Server-side persistent chat log saved to `chat_log.txt` (`ChatLogger`)

---

## Architecture Diagram (ASCII)

```text
+-----------------------+          TCP Socket (Port 5000)         +----------------------------------+
|  ChatClient JVM #1    |   Serialized Message Objects (IPC)      |          ChatServer JVM          |
|  (Swing GUI - Alice)  | <=====================================> |                                  |
+-----------------------+                                         |  ServerSocket(5000) accept loop  |
                                                                  |         |                        |
+-----------------------+          TCP Socket (Port 5000)         |         +--> Thread: ClientHandler (Alice)
|  ChatClient JVM #2    |   Serialized Message Objects (IPC)      |         +--> Thread: ClientHandler (Bob)
|  (Swing GUI - Bob)    | <=====================================> |         +--> Thread: ClientHandler (Charlie)
+-----------------------+                                         |                                  |
                                                                  |  Map<String, ClientHandler>      |
+-----------------------+          TCP Socket (Port 5000)         |    (ConcurrentHashMap)           |
|  ChatClient JVM #3    |   Serialized Message Objects (IPC)      |                                  |
|  (Swing GUI - Charlie)| <=====================================> |  CommandFactory -> Command       |
+-----------------------+                                         |    (/users, /msg, /quit)         |
                                                                  |                                  |
                                                                  |  ChatLogger (Singleton)          |
                                                                  |    └──> chat_log.txt             |
                                                                  +----------------------------------+
```

---

## Project Structure

```text
OOPS/
├── CONCEPTS_GUIDE.md
├── README.md
└── src/
    └── com/
        └── chatroom/
            ├── ChatClient.java
            ├── ChatLogger.java
            ├── ChatServer.java
            ├── ClientHandler.java
            ├── Command.java
            ├── CommandFactory.java
            ├── DuplicateUsernameException.java
            ├── Message.java
            ├── PrivateMsgCommand.java
            ├── QuitCommand.java
            └── UsersCommand.java
```

---

## How to Compile and Run

> **Prerequisite:** Java Development Kit (JDK) 11 or higher.

### 1. Compile all Java files

From the project root (`OOPS/`):

```bash
javac -d out src/com/chatroom/*.java
```

This compiles all `.class` files into the `out/` directory.

### 2. Run the Server (Terminal 1)

```bash
java -cp out com.chatroom.ChatServer
```

You should see:
```text
=========================================
  IPC Chat Server starting on port 5000
=========================================
[Server] Waiting for client connections...
```

### 3. Run Clients (Terminals 2, 3, 4 — separate JVM processes)

Open a new terminal for each client and run:

```bash
java -cp out com.chatroom.ChatClient
```

### 4. Stop the Server

In the terminal running `ChatServer`, press **`Ctrl + C`**.

*(If port `5000` is still busy in the background, find and stop the process with `lsof -ti :5000` followed by `kill <PID>`.)*

### 5. Running Across Multiple Laptops (Same Wi-Fi / Hotspot)

1. Start `ChatServer` on one laptop (the host).
2. Find the host's local IP address (on macOS: `ipconfig getifaddr en0`).
3. On other laptops on the same Wi-Fi, run `java -cp out com.chatroom.ChatClient` and enter that local IP instead of `localhost` in the **Server Host** box.

---

## Demo Script (1 Server + 3 Clients)

1. **Start the server** in Terminal 1:
   `java -cp out com.chatroom.ChatServer`
2. **Start Client 1** in Terminal 2:
   - Enter Username: `Alice`, Server Host: `localhost`
   - Observe `"Alice joined the chat"` and `"Commands: /users, /msg, /quit"`.
3. **Start Client 2** in Terminal 3:
   - Enter Username: `Bob`, Server Host: `localhost`
   - Both Alice and Bob see `"Bob joined the chat"`.
4. **Start Client 3** in Terminal 4:
   - Enter Username: `Charlie`, Server Host: `localhost`
   - (Optional error test: try connecting another client as `Alice` to see `DuplicateUsernameException` reject it cleanly!)
5. **Public Chat:**
   - In Alice's window, send: `Hello everyone!`
   - Verify Bob and Charlie both see `[HH:mm] Alice: Hello everyone!`.
6. **List Online Users (`/users`):**
   - In Bob's window, send: `/users`
   - Only Bob receives: `[HH:mm] Server: Online users (3): Alice, Bob, Charlie`.
7. **Private Message (`/msg` or Dropdown):**
   - In Alice's window, select **Charlie** in the **To:** dropdown and send `Meet after lab?` (or type `/msg Charlie Meet after lab?`).
   - Only Alice and Charlie see `[Private -> Charlie] [HH:mm] Alice: Meet after lab?`. Bob does **not** see it.
   - Switch the dropdown back to **Public (Everyone)** for normal public chat.
   - Try `/msg UnknownUser hi` to see the error message `"User 'UnknownUser' is not online."`.
8. **Disconnect (`/quit`):**
   - In Charlie's window, send: `/quit`
   - Charlie disconnects cleanly; Alice and Bob see `"Charlie left the chat"`.
9. **Check Server Log:**
   - Open `chat_log.txt` in the project directory to confirm all messages and timestamps were recorded.

---

## Viva Notes

### What is IPC?
**Inter-Process Communication (IPC)** is the mechanism that allows separate OS processes—each with its own private memory space—to exchange data and coordinate actions. In this project, `ChatServer` and every `ChatClient` run in separate JVM processes, so they cannot share Java objects in memory; instead, they communicate over TCP sockets using serialized `Message` objects.

### Why Sockets?
- Sockets work across separate processes on the same machine (`localhost`) **and** across different computers on a network without changing code.
- TCP (`java.net.Socket` and `java.net.ServerSocket`) provides reliable, ordered, byte-stream delivery, which is essential for `ObjectInputStream` / `ObjectOutputStream` serialization.

### Why One Thread per Client?
`ObjectInputStream.readObject()` is a **blocking call** — it pauses the thread until the client sends data. If the server handled all clients on a single thread, one idle client waiting to type would freeze the entire chat room for everyone else. Giving each `ClientHandler` its own `Thread` lets the server accept new clients and read messages from all connected clients concurrently.

### What Does `synchronized` Do?
`synchronized` ensures **mutual exclusion** (only one thread at a time can execute that method on the object).
- On `ChatServer.broadcast(Message)` and `sendPrivate(Message)`, it prevents race conditions and guarantees messages are delivered to clients in a consistent order.
- On `ClientHandler.sendMessage(Message)` and `ChatLogger.log(Message)`, it stops two threads from writing simultaneously to the same `ObjectOutputStream` or `chat_log.txt` file, preventing stream/log corruption.

---

### Where Each OOP Concept Is Used

| OOP / Java Concept | Class Name | How It Is Used |
|---|---|---|
| **Encapsulation** | `Message` | Declares `sender`, `text`, `type`, `timestamp`, and `recipient` as `private final` with getters only (no setters). |
| **Abstraction** | `Command` | Abstract base class declaring `execute(...)` and `getName()` without concrete implementation. |
| **Inheritance** | `UsersCommand`, `PrivateMsgCommand`, `QuitCommand`, `ChatClient` | Command classes extend `Command`; `ChatClient` extends `javax.swing.JFrame`. |
| **Polymorphism** | `ClientHandler` + `Command` subclasses | `ClientHandler` calls `command.execute(this, server, parts)` via a `Command` reference without knowing the concrete subclass. |
| **Interface** | `ClientHandler` | Implements `java.lang.Runnable` so each client handler can execute inside a `Thread`. |
| **Exception Handling** | `DuplicateUsernameException`, `ClientHandler`, `ChatLogger`, `ChatClient` | Custom checked exception (`DuplicateUsernameException`), `try-catch-finally` for socket cleanup, and `try-with-resources` for `ServerSocket` and file I/O. |
| **Collections** | `ChatServer`, `CommandFactory`, `UsersCommand`, `ChatClient` | `ConcurrentHashMap<String, ClientHandler>` for online users, `HashMap<String, Command>` for commands, `ArrayList<String>` for user lists, and `HashMap<String, Color>` for per-user chat colors. |
| **Multithreading** | `ChatServer`, `ClientHandler`, `ChatClient` | One thread per client on the server; Swing EDT + background `ServerListener` thread on the client; `synchronized` broadcast and send methods. |
| **File I/O** | `ChatLogger` | Uses `BufferedWriter` and `FileWriter("chat_log.txt", true)` in append mode to persist chat history. |
| **Design Patterns** | `CommandFactory`, `ChatLogger` | **Factory Pattern** in `CommandFactory.getCommand(...)`; **Singleton Pattern** in `ChatLogger.getInstance()`. |
| **Serialization** | `Message` | Implements `Serializable` so `Message` objects are converted to bytes and reconstructed across JVM processes over `ObjectOutputStream`/`ObjectInputStream`. |

---

### 10 Likely Viva Questions & Short Answers

1. **Q: Why does `Message` implement `Serializable`?**
   **A:** `Serializable` is a marker interface that tells Java's `ObjectOutputStream` and `ObjectInputStream` that `Message` objects can be converted into a byte stream to travel across the network/IPC socket and reconstructed in another JVM.

2. **Q: Why must `ObjectOutputStream` be created and flushed before `ObjectInputStream`?**
   **A:** Constructing an `ObjectInputStream` blocks until it reads the stream header sent by the remote `ObjectOutputStream`. If both client and server create `ObjectInputStream` first, both wait forever (deadlock). Creating and flushing `ObjectOutputStream` first avoids this.

3. **Q: Why did you use `ConcurrentHashMap` instead of a regular `HashMap` in `ChatServer`?**
   **A:** Multiple client threads add, read, and remove entries concurrently when users join or leave. `ConcurrentHashMap` is thread-safe and prevents `ConcurrentModificationException` and data corruption.

4. **Q: How is `DuplicateUsernameException` different from `RuntimeException`?**
   **A:** `DuplicateUsernameException` extends `Exception`, making it a **checked exception**. The compiler forces callers (`ClientHandler`) to explicitly catch or declare it, ensuring duplicate logins are always handled.

5. **Q: How does the Factory Pattern help in `CommandFactory`?**
   **A:** It decouples command lookup from `ClientHandler`. To add a new command (like `/help`), you just create a new `Command` subclass and register it in `CommandFactory` without changing `ClientHandler`'s message loop.

6. **Q: How is the Singleton Pattern implemented in `ChatLogger`?**
   **A:** `ChatLogger` has a `private` constructor so no one can instantiate it with `new`, a `private static ChatLogger instance`, and a `public static synchronized ChatLogger getInstance()` method that returns the single shared instance.

7. **Q: Why do UI updates in `ChatClient` use `SwingUtilities.invokeLater(...)`?**
   **A:** Swing components (like `JTextPane` and `JComboBox`) are **not thread-safe** and must only be modified on the Event Dispatch Thread (EDT). Because incoming messages arrive on the background `ServerListener` thread, `invokeLater` schedules the UI update safely onto the EDT.

8. **Q: What happens if a client closes the window abruptly without typing `/quit`?**
   **A:** The server's `in.readObject()` throws `EOFException` or `SocketException`, which jumps to the `finally` block in `ClientHandler.run()`. That block removes the user from `onlineUsers`, broadcasts `"<user> left the chat"`, and closes the socket cleanly.

9. **Q: Why is `serialVersionUID` declared in `Message` and `DuplicateUsernameException`?**
   **A:** It assigns an explicit version ID to the serialized class so that sender and receiver JVMs agree on class compatibility during deserialization instead of relying on compiler-generated hashes.

10. **Q: What is the difference between `ServerSocket` and `Socket`?**
    **A:** `ServerSocket` runs only on the server to listen on a port (`5000`) and accept incoming connection requests. When a client connects, `accept()` returns a `Socket`, which represents the actual two-way TCP communication endpoint between the server and that specific client.
