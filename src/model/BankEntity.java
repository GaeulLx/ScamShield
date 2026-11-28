package scamshield.model;

/**
 * A suspicious bank account entity.
 *
 * Malaysian bank account numbers are 9–16 digits. Public results
 * mask all but the last four digits.
 */
public class BankEntity extends Entity {

    public BankEntity(String entityId, String identifier) {
        super(entityId, identifier);
    }

    /**
     * @return the normalised pure-digit form of the account number.
     */
    @Override
    public String getNormalisedIdentifier() {
        return normalise();
    }

    /**
     * @return the last four digits of the account number, or the raw
     *         identifier if it is too short to mask.
     */
    @Override
    public String getDisplayIdentifier() {
        String digits = normalise();
        if (digits.length() <= 4) {
            return digits;
        }
        return "******" + digits.substring(digits.length() - 4);
    }

    /**
     * A valid bank account number contains 9–16 digits with no other
     * characters.
     *
     * @return true if the identifier is a validly formatted account number.
     */
    @Override
    public boolean validateIdentifier() {
        String digits = normalise();
        return digits.length() >= 9 && digits.length() <= 16
                && digits.matches("[0-9]+");
    }

    /**
     * Strips spaces and dashes so stored identifiers are pure digit strings.
     *
     * @return the normalised digit string.
     */
    private String normalise() {
        String cleaned = getIdentifier() == null ? "" : getIdentifier();
        return cleaned.replaceAll("[ \\-]", "");
    }

    @Override
    public String getEntityType() {
        return "BANK";
    }
}
