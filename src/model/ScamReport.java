package scamshield.model;

/**
 * A scam report submitted by a member of the public.
 *
 * A report supports a maximum of five entities and three evidence
 * screenshots (photo paths). The duplicateFlag marks reports that
 * look like duplicates of earlier submissions; administrators review
 * them — ScamShield never auto-rejects a report.
 */
public class ScamReport {

    /** Maximum number of entities referenced by one report. */
    public static final int MAX_ENTITIES = 5;

    /** Maximum number of evidence files attached to one report. */
    public static final int MAX_EVIDENCE = 3;

    private String reportId;
    private String description;
    private String evidenceDescription;
    private String[] entityIds;
    private int entityCount;
    private String[] evidencePaths;
    private int evidenceCount;
    private String submissionDate;
    private String status;
    private String duplicateFlag;

    /** No-argument constructor: creates an empty, PENDING report. */
    public ScamReport() {
        this.entityIds = new String[MAX_ENTITIES];
        this.entityCount = 0;
        this.evidencePaths = new String[MAX_EVIDENCE];
        this.evidenceCount = 0;
        this.status = "PENDING";
        this.duplicateFlag = "NONE";
    }

    /**
     * Parameterised constructor for a report with its core fields.
     *
     * @param reportId           unique report id, e.g. "R001"
     * @param description        what the user experienced
     * @param evidenceDescription free-text description of any evidence
     * @param submissionDate     ISO-formatted date/time string
     */
    public ScamReport(String reportId, String description,
                      String evidenceDescription, String submissionDate) {
        this();
        this.reportId = reportId;
        this.description = description;
        this.evidenceDescription = evidenceDescription;
        this.submissionDate = submissionDate;
    }

    /**
     * Copy constructor: creates an independent copy of another report.
     * Array fields are copied element by element so the copy shares no
     * state with the original.
     */
    public ScamReport(ScamReport other) {
        this();
        this.reportId = other.reportId;
        this.description = other.description;
        this.evidenceDescription = other.evidenceDescription;
        this.submissionDate = other.submissionDate;
        this.status = other.status;
        this.duplicateFlag = other.duplicateFlag;
        for (int i = 0; i < other.entityCount; i++) {
            this.entityIds[i] = other.entityIds[i];
        }
        this.entityCount = other.entityCount;
        for (int i = 0; i < other.evidenceCount; i++) {
            this.evidencePaths[i] = other.evidencePaths[i];
        }
        this.evidenceCount = other.evidenceCount;
    }

    /**
     * Adds an entity reference to this report.
     *
     * @param entityId the entity id to add, e.g. "E001"
     * @return true if added; false if the entity array is full
     */
    public boolean addEntity(String entityId) {
        if (entityCount >= MAX_ENTITIES || entityId == null || entityId.isEmpty()) {
            return false;
        }
        entityIds[entityCount] = entityId;
        entityCount++;
        return true;
    }

    /**
     * Attaches an evidence file to this report.
     *
     * @param filePath path of the screenshot file
     * @return true if attached; false if the evidence array is full
     */
    public boolean addEvidence(String filePath) {
        if (evidenceCount >= MAX_EVIDENCE || filePath == null || filePath.isEmpty()) {
            return false;
        }
        evidencePaths[evidenceCount] = filePath;
        evidenceCount++;
        return true;
    }

    /**
     * Removes the evidence file at the given index by shifting the
     * remaining entries left, so the array never contains gaps.
     *
     * @param index position of the evidence to remove
     * @return true if removed; false if the index is out of range
     */
    public boolean removeEvidence(int index) {
        if (index < 0 || index >= evidenceCount) {
            return false;
        }
        for (int i = index; i < evidenceCount - 1; i++) {
            evidencePaths[i] = evidencePaths[i + 1];
        }
        evidencePaths[evidenceCount - 1] = null;
        evidenceCount--;
        return true;
    }

    /**
     * @return a semicolon-joined copy of this report's entity ids.
     */
    public String entityIdsAsString() {
        if (entityCount == 0) {
            return "";
        }
        String joined = entityIds[0];
        for (int i = 1; i < entityCount; i++) {
            joined = joined + ";" + entityIds[i];
        }
        return joined;
    }

    /**
     * Replaces this report's entity ids from a semicolon-separated
     * string, e.g. "E001;E002".
     */
    public void setEntityIdsFromString(String joined) {
        entityCount = 0;
        if (joined == null || joined.isEmpty()) {
            return;
        }
        String[] parts = joined.split(";");
        for (int i = 0; i < parts.length && entityCount < MAX_ENTITIES; i++) {
            entityIds[entityCount] = parts[i];
            entityCount++;
        }
    }

    /**
     * @return the evidence paths as a semicolon-joined string.
     */
    public String evidencePathsAsString() {
        if (evidenceCount == 0) {
            return "";
        }
        String joined = evidencePaths[0];
        for (int i = 1; i < evidenceCount; i++) {
            joined = joined + ";" + evidencePaths[i];
        }
        return joined;
    }

    public void setEvidencePathsFromString(String joined) {
        evidenceCount = 0;
        if (joined == null || joined.isEmpty()) {
            return;
        }
        String[] parts = joined.split(";");
        for (int i = 0; i < parts.length && evidenceCount < MAX_EVIDENCE; i++) {
            evidencePaths[evidenceCount] = parts[i];
            evidenceCount++;
        }
    }

    /**
     * @return true if both reports share a report id, or if both have
     *         at least one identical entity id and equal descriptions.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || this.getClass() != obj.getClass()) {
            return false;
        }
        ScamReport other = (ScamReport) obj;
        if (reportId != null && reportId.equals(other.reportId)) {
            return true;
        }
        if (description == null || !description.equalsIgnoreCase(other.description)) {
            return false;
        }
        for (int i = 0; i < entityCount; i++) {
            for (int j = 0; j < other.entityCount; j++) {
                if (entityIds[i] != null && entityIds[i].equals(other.entityIds[j])) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @return a one-line summary of this report for console display.
     */
    @Override
    public String toString() {
        return reportId + " [" + status + "] " + description
                + " (entities: " + entityIdsAsString() + ")";
    }

    public String getReportId() {
        return reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getEvidenceDescription() {
        return evidenceDescription;
    }

    public void setEvidenceDescription(String evidenceDescription) {
        this.evidenceDescription = evidenceDescription;
    }

    public String getEntityId(int index) {
        if (index < 0 || index >= entityCount) {
            return null;
        }
        return entityIds[index];
    }

    public int getEntityCount() {
        return entityCount;
    }

    public String getEvidencePath(int index) {
        if (index < 0 || index >= evidenceCount) {
            return null;
        }
        return evidencePaths[index];
    }

    public int getEvidenceCount() {
        return evidenceCount;
    }

    public String getSubmissionDate() {
        return submissionDate;
    }

    public void setSubmissionDate(String submissionDate) {
        this.submissionDate = submissionDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDuplicateFlag() {
        return duplicateFlag;
    }

    public void setDuplicateFlag(String duplicateFlag) {
        this.duplicateFlag = duplicateFlag;
    }
}
