package scamshield.model;

/**
 * A suspicious website entity.
 *
 * Validation accepts http://, https:// or bare-domain forms.
 * The stored identifier is normalised to a lowercase bare domain
 * (path and query stripped) so that example.com and
 * https://Example.com/a?b=1 are recognised as the same entity.
 */
public class WebsiteEntity extends Entity {

    public WebsiteEntity(String entityId, String identifier) {
        super(entityId, identifier);
    }

    /**
     * @return the normalised lowercase bare domain.
     */
    @Override
    public String getNormalisedIdentifier() {
        return normalise();
    }

    /**
     * @return the normalised lowercase domain for public display.
     */
    @Override
    public String getDisplayIdentifier() {
        return normalise();
    }

    /**
     * A valid website identifier has a domain consisting of one or more
     * labels of letters, digits and hyphens, separated by dots, with at
     * least one dot present and labels not starting or ending in a hyphen.
     *
     * @return true if the identifier is a validly formatted website.
     */
    @Override
    public boolean validateIdentifier() {
        String domain = normalise();
        if (domain.isEmpty()) {
            return false;
        }
        if (domain.startsWith(".") || domain.endsWith(".")) {
            return false;
        }
        String[] labels = domain.split("\\.");
        if (labels.length < 2) {
            return false;
        }
        for (String label : labels) {
            if (!labelLabelIsValid(label)) {
                return false;
            }
        }
        return true;
    }

    private boolean labelLabelIsValid(String label) {
        if (label.isEmpty() || label.startsWith("-") || label.endsWith("-")) {
            return false;
        }
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '-') {
                return false;
            }
        }
        return true;
    }

    /**
     * Lowercases, strips the scheme and "www.", and removes any path,
     * query or fragment so comparisons and storage are consistent.
     *
     * @return the normalised domain string.
     */
    private String normalise() {
        String url = getIdentifier() == null ? "" : getIdentifier().trim().toLowerCase();
        if (url.isEmpty()) {
            return "";
        }
        if (url.startsWith("https://")) {
            url = url.substring(8);
        } else if (url.startsWith("http://")) {
            url = url.substring(7);
        }
        int cut = url.length();
        int slash = url.indexOf('/');
        if (slash >= 0 && slash < cut) {
            cut = slash;
        }
        int query = url.indexOf('?');
        if (query >= 0 && query < cut) {
            cut = query;
        }
        int hash = url.indexOf('#');
        if (hash >= 0 && hash < cut) {
            cut = hash;
        }
        String domain = url.substring(0, cut);
        if (domain.startsWith("www.")) {
            domain = domain.substring(4);
        }
        return domain;
    }

    @Override
    public String getEntityType() {
        return "WEBSITE";
    }
}
