package scamshield.model;

/**
 * Abstract parent class for all suspicious entities tracked by ScamShield.
 *
 * The three concrete subclasses (PhoneEntity, BankEntity, WebsiteEntity)
 * override the abstract methods to provide their own validation and
 * display behaviour — this is the core inheritance/polymorphism
 * demonstration for the coursework.
 *
 * Report counts and evidence strength are calculated from approved
 * reports by the service layer, not stored here, so statistics never
 * go stale.
 */
public abstract class Entity {

    private String entityId;
    private String identifier;
    private String status;

    public Entity(String entityId, String identifier) {
        this.entityId = entityId;
        this.identifier = identifier;
        this.status = "PENDING";
    }

    /**
     * @return the type-aware normalised identifier used for
     *         comparisons and storage (e.g. phones as local digit
     *         form, websites as lowercase bare domains).
     */
    public abstract String getNormalisedIdentifier();

    /**
     * @return the masked/normalised identifier suitable for public display.
     */
    public abstract String getDisplayIdentifier();

    /**
     * @return true if the stored identifier is a validly formatted
     *         identifier of this entity type.
     */
    public abstract boolean validateIdentifier();

    /**
     * @return the entity type label, e.g. "PHONE".
     */
    public abstract String getEntityType();

    /**
     * @return true if this entity is considered equal to another object
     *         of the same class with the same identifier.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || this.getClass() != obj.getClass()) {
            return false;
        }
        Entity other = (Entity) obj;
        return this.identifier != null && this.identifier.equals(other.identifier);
    }

    /**
     * @return a console-friendly one-line description of this entity.
     */
    @Override
    public String toString() {
        return getEntityType() + " " + getDisplayIdentifier() + " (" + entityId + ")";
    }

    public String getEntityId() {
        return entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getIdentifier() {
        return identifier;
    }

    public void setIdentifier(String identifier) {
        this.identifier = identifier;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
