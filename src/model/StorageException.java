package scamshield.model;

/**
 * Thrown when reading or writing a data file fails, or when a
 * record cannot be parsed.
 */
public class StorageException extends Exception {

    /**
     * @param message describes the file operation that failed.
     */
    public StorageException(String message) {
        super(message);
    }

    /**
     * @param message describes the file operation that failed.
     * @param cause   the underlying IOException, preserved for diagnosis.
     */
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
