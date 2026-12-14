package exception;

/** Thrown when a request for the same skill is already pending/accepted between two students. */
public class DuplicateRequestException extends Exception {
    public DuplicateRequestException(String message) { super(message); }
}
