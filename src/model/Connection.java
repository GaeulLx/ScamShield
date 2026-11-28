package scamshield.model;

/**
 * An evidence-backed relationship between two suspicious entities,
 * created only when an administrator explicitly approves the
 * supporting report and identifies the supported relationship.
 *
 * A connection always references the report that supports it; a
 * pending report can never create a public connection.
 */
public class Connection {

    private String connectionId;
    private String entityId1;
    private String entityId2;
    private String reportId;
    private String status;
    private String dateCreated;

    public Connection() {
        this.status = "APPROVED";
    }

    /**
     * @param connectionId unique connection id, e.g. "C001"
     * @param entityId1    first entity of the relationship
     * @param entityId2    second entity of the relationship
     * @param reportId     the report supporting this connection
     * @param status       connection status
     * @param dateCreated  ISO-formatted date string
     */
    public Connection(String connectionId, String entityId1, String entityId2,
                      String reportId, String status, String dateCreated) {
        this.connectionId = connectionId;
        this.entityId1 = entityId1;
        this.entityId2 = entityId2;
        this.reportId = reportId;
        this.status = status;
        this.dateCreated = dateCreated;
    }

    /**
     * @param entityId an entity id
     * @return true if this connection links that entity to another.
     */
    public boolean involvesEntity(String entityId) {
        return entityId != null
                && (entityId.equals(entityId1) || entityIdId2Matches(entityId));
    }

    private boolean entityIdId2Matches(String entityId) {
        return entityId.equals(entityId2);
    }

    /**
     * @param entityId an entity id involved in this connection
     * @return the id of the other entity in the relationship, or null
     *         if the given entity is not part of this connection.
     */
    public String getOtherEntity(String entityId) {
        if (entityId == null) {
            return null;
        }
        if (entityId.equals(entityId1)) {
            return entityId2;
        }
        if (entityId.equals(entityId2)) {
            return entityId1;
        }
        return null;
    }

    /**
     * @return true if both connections link the same pair of entities
     *         (order-insensitive) and reference the same report.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || this.getClass() != obj.getClass()) {
            return false;
        }
        Connection other = (Connection) obj;
        boolean samePair = (entityId1 != null && entityId1.equals(other.entityId1)
                && entityId2 != null && entityId2.equals(other.entityId2))
                || (entityId1 != null && entityId1.equals(other.entityId2)
                && entityId2 != null && entityId2.equals(other.entityId1));
        return samePair && reportId != null && reportId.equals(other.reportId);
    }

    /**
     * @return a one-line summary for console display.
     */
    @Override
    public String toString() {
        return connectionId + ": " + entityId1 + " <-> " + entityId2
                + " (report " + reportId + ", " + status + ")";
    }

    public String getConnectionId() {
        return connectionId;
    }

    public void setConnectionId(String connectionId) {
        this.connectionId = connectionId;
    }

    public String getEntityId1() {
        return entityId1;
    }

    public void setEntityId1(String entityId1) {
        this.entityId1 = entityId1;
    }

    public String getEntityId2() {
        return entityId2;
    }

    public void setEntityId2(String entityId2) {
        this.entityId2 = entityId2;
    }

    public String getReportId() {
        return reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDateCreated() {
        return dateCreated;
    }

    public void setDateCreated(String dateCreated) {
        this.dateCreated = dateCreated;
    }
}
