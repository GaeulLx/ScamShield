package scamshield.model;

/**
 * Thrown when an AI request fails (connection error, timeout,
 * malformed response or service unavailable).
 *
 * Callers should catch this and fall back to rule-based behaviour
 * rather than terminating the application.
 */
public class AIServiceException extends Exception {

    /**
     * @param message describes the AI failure for logging/display.
     */
    public AIServiceException(String message) {
        super(message);
    }

    /**
     * @param message describes the AI failure.
     * @param cause   the underlying exception, preserved for diagnosis.
     */
    public AIServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
