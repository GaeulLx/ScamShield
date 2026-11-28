package scamshield.model;

/**
 * Thrown when user input fails validation (empty text, malformed
 * URL, unsupported entity type, and similar cases).
 */
public class InvalidInputException extends Exception {

    /**
     * @param message describes what was wrong with the input.
     */
    public InvalidInputException(String message) {
        super(message);
    }
}
