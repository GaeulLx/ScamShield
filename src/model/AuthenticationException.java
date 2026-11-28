package scamshield.model;

/**
 * Thrown when administrator authentication fails or a protected
 * operation is attempted without a valid session.
 */
public class AuthenticationException extends Exception {

    /**
     * @param message describes the authentication failure.
     */
    public AuthenticationException(String message) {
        super(message);
    }
}
