package scamshield.model;

/**
 * A suspicious phone number entity.
 *
 * Validation follows the Malaysian mobile format with optional
 * country code: 60123456789 or 0123456789 (10–12 digits).
 * Public results mask all but the last four digits.
 */
public class PhoneEntity extends Entity {

    public PhoneEntity(String entityId, String identifier) {
        super(entityId, identifier);
    }

    /**
     * @return the normalised local digit form of the phone number.
     */
    @Override
    public String getNormalisedIdentifier() {
        return normalise();
    }

    /**
     * @return the last four digits of the phone number, or the raw
     *         identifier if it is too short to mask.
     */
    @Override
    public String getDisplayIdentifier() {
        String digits = normalise();
        if (digits.length() <= 4) {
            return digits;
        }
        return "****" + digits.substring(digits.length() - 4);
    }

    /**
     * A valid phone number contains 10–12 digits, optionally prefixed
     * with a '+' or leading zero.
     *
     * @return true if the identifier is a validly formatted phone number.
     */
    @Override
    public boolean validateIdentifier() {
        String digits = normalise();
        return digits.length() >= 10 && digits.length() <= 12
                && digits.matches("[0-9]+");
    }

    /**
     * Strips spaces, dashes and parentheses, and converts a leading
     * '60' country code to the local '0' form for consistent storage.
     *
     * @return the normalised digit string.
     */
    private String normalise() {
        String cleaned = identifier().replaceAll("[ \\-()]", "");
        if (cleaned.startsWith("+60")) {
            cleaned = "0" + cleaned.substring(3);
        } else if (cleaned.startsWith("60") && cleaned.length() >= 12) {
            cleaned = "0" + cleaned.substring(2);
        }
        return cleaned;
    }

    private String identifier() {
        return getIdentifier() == null ? "" : getIdentifier();
    }

    @Override
    public String getEntityType() {
        return "PHONE";
    }
}
