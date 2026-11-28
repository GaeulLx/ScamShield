package scamshield.model;

/**
 * Thrown when a requested report does not exist in the system.
 */
public class ReportNotFoundException extends Exception {

    /**
     * @param message identifies the report id that was not found.
     */
    public ReportNotFoundException(String message) {
        super(message);
    }
}
