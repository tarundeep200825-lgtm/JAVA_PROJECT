package exception;

/** Thrown when two students try to chat before their request was accepted. */
public class ChatLockedException extends Exception {
    public ChatLockedException(String message) { super(message); }
}
