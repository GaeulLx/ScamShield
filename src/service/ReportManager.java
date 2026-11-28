package scamshield.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import scamshield.model.BankEntity;
import scamshield.model.Entity;
import scamshield.model.InvalidInputException;
import scamshield.model.PhoneEntity;
import scamshield.model.ReportNotFoundException;
import scamshield.model.ScamReport;
import scamshield.model.StorageException;
import scamshield.model.WebsiteEntity;
import scamshield.storage.FileManager;

/**
 * Handles report submission: validation, entity registration,
 * duplicate flagging and persistence.
 *
 * A submitted report starts as PENDING with duplicateFlag NONE.
 * When an earlier report shares entity identifiers and a matching
 * description, the new report is flagged POSSIBLE — flagged reports
 * are only ever reviewed by an administrator, never auto-rejected.
 */
public class ReportManager {

    private final FileManager fileManager;

    /**
     * @param fileManager shared data owner
     */
    public ReportManager(FileManager fileManager) {
        this.fileManager = fileManager;
    }

    /**
     * Validates and stores a report, registering any referenced
     * entities, then persists the changes.
     *
     * Precondition: report has a description; referenced identifiers
     * are supplied through the entity id mechanism in
     * registerEntity.
     *
     * @param report the report to submit
     * @return the stored report's id, e.g. "R001"
     * @throws InvalidInputException if validation fails
     * @throws StorageException if persistence fails
     */
    public String submitReport(ScamReport report) throws InvalidInputException, StorageException {
        if (!validateReport(report)) {
            throw new InvalidInputException("Report failed validation.");
        }
        report.setReportId(nextReportId());
        if (report.getSubmissionDate() == null || report.getSubmissionDate().isEmpty()) {
            report.setSubmissionDate(now());
        }
        report.setStatus("PENDING");
        if (checkDuplicate(report)) {
            report.setDuplicateFlag("POSSIBLE");
            System.out.println("Warning: report looks like a duplicate of an "
                    + "existing submission; flagged for administrator review.");
        }
        if (!fileManager.addReport(report)) {
            throw new StorageException("Report storage is full; report not saved.");
        }
        fileManager.saveReports();
        return report.getReportId();
    }

    /**
     * A valid report has a description of at least 10 characters and
     * references at least one entity.
     *
     * @param report the report to check
     * @return true if the report can be submitted
     */
    public boolean validateReport(ScamReport report) {
        if (report == null) {
            return false;
        }
        if (report.getDescription() == null
                || report.getDescription().trim().length() < 10) {
            return false;
        }
        return report.getEntityCount() >= 1;
    }

    /**
     * Registers a new entity for a report submission. If the
     * identifier already exists in approved intelligence the
     * existing entity is reused; otherwise a new PENDING entity is
     * created with the next entity id.
     *
     * @param type       "PHONE", "BANK" or "WEBSITE"
     * @param identifier the raw identifier from the user
     * @return the entity id to attach to the report
     * @throws InvalidInputException on an unknown type or an
     *                               identifier that fails validation
     * @throws StorageException if the entity cannot be persisted
     */
    public String registerEntity(String type, String identifier)
            throws InvalidInputException, StorageException {
        Entity entity = createTypedEntity(nextEntityId(), type, identifier);
        if (entity == null) {
            throw new InvalidInputException("Unknown entity type: " + type);
        }
        if (!entity.validateIdentifier()) {
            throw new InvalidInputException("Invalid " + type + " identifier: " + identifier);
        }
        // Store the canonical form (e.g. "0123456789", "fake-bank.example")
        // so every record of the same identifier is byte-identical.
        entity.setIdentifier(entity.getNormalisedIdentifier());
        Entity existing = findExistingByIdentifier(entity);
        if (existing != null) {
            return existing.getEntityId();
        }
        if (!fileManager.addEntity(entity)) {
            throw new StorageException("Entity storage is full; entity not saved.");
        }
        fileManager.saveEntities();
        return entity.getEntityId();
    }

    /**
     * Flags the report as a possible duplicate when an existing
     * report shares at least one entity and an equal description.
     * The nested scan uses a labelled loop (the coursework label
     * technique): once a shared entity confirms the match, both
     * loops exit at once.
     *
     * @param report the report about to be submitted
     * @return true if a possible duplicate was found
     */
    public boolean checkDuplicate(ScamReport report) {
        boolean found = false;
        int reportCount = fileManager.getReportCount();
        duplicateCheck:
        for (int i = 0; i < reportCount; i++) {
            ScamReport existing = fileManager.getReport(i);
            if (existing.getDescription() == null || report.getDescription() == null) {
                continue;
            }
            if (!existing.getDescription().equalsIgnoreCase(report.getDescription())) {
                continue;
            }
            for (int j = 0; j < existing.getEntityCount(); j++) {
                for (int k = 0; k < report.getEntityCount(); k++) {
                    if (existing.getEntityId(j) != null
                            && existing.getEntityId(j).equals(report.getEntityId(k))) {
                        found = true;           // match confirmed
                        break duplicateCheck;   // stop searching entirely
                    }
                }
            }
        }
        return found;
    }

    /**
     * Finds a stored report by id (linear search; report ids are not
     * guaranteed sorted).
     *
     * @param reportId the id to find, e.g. "R001"
     * @return the report
     * @throws ReportNotFoundException if no report has that id
     */
    public ScamReport findReport(String reportId) throws ReportNotFoundException {
        int reportCount = fileManager.getReportCount();
        for (int i = 0; i < reportCount; i++) {
            ScamReport r = fileManager.getReport(i);
            if (r.getReportId() != null && r.getReportId().equals(reportId)) {
                return r;
            }
        }
        throw new ReportNotFoundException("Report " + reportId + " not found.");
    }

    /**
     * Collects the reports still awaiting moderation.
     *
     * @return the pending reports (never null; may be empty)
     */
    public ScamReport[] getPendingReports() {
        ScamReport[] pending = new ScamReport[fileManager.getReportCount()];
        int found = 0;
        int reportCount = fileManager.getReportCount();
        for (int i = 0; i < reportCount; i++) {
            ScamReport r = fileManager.getReport(i);
            if ("PENDING".equalsIgnoreCase(r.getStatus())) {
                pending[found] = r;
                found++;
            }
        }
        ScamReport[] result = new ScamReport[found];
        for (int i = 0; i < found; i++) {
            result[i] = pending[i];
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Id generation
    // ------------------------------------------------------------------

    /**
     * Next report id in the sequence R001, R002, ... determined from
     * the highest stored numeric suffix, so ids never collide even
     * after deletions.
     */
    public String nextReportId() {
        int highest = 0;
        int reportCount = fileManager.getReportCount();
        for (int i = 0; i < reportCount; i++) {
            int number = numericSuffix(fileManager.getReport(i).getReportId(), 'R');
            if (number > highest) {
                highest = number;
            }
        }
        return String.format("R%03d", highest + 1);
    }

    /**
     * Next entity id in the sequence E001, E002, ...
     */
    public String nextEntityId() {
        int highest = 0;
        int entityCount = fileManager.getEntityCount();
        for (int i = 0; i < entityCount; i++) {
            int number = numericSuffix(fileManager.getEntity(i).getEntityId(), 'E');
            if (number > highest) {
                highest = number;
            }
        }
        return String.format("E%03d", highest + 1);
    }

    /**
     * Next connection id in the sequence C001, C002, ...
     */
    public String nextConnectionId() {
        int highest = 0;
        int connectionCount = fileManager.getConnectionCount();
        for (int i = 0; i < connectionCount; i++) {
            int number = numericSuffix(fileManager.getConnection(i).getConnectionId(), 'C');
            if (number > highest) {
                highest = number;
            }
        }
        return String.format("C%03d", highest + 1);
    }

    /**
     * Parses the numeric part of an id like "R007" whose first
     * character must match the expected prefix.
     */
    private int numericSuffix(String id, char prefix) {
        if (id == null || id.length() < 2 || id.charAt(0) != prefix) {
            return 0;
        }
        try {
            return Integer.parseInt(id.substring(1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * @return the current time as an ISO-formatted timestamp.
     */
    public String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Entity createTypedEntity(String entityId, String type, String identifier) {
        if ("PHONE".equalsIgnoreCase(type)) {
            return new PhoneEntity(entityId, identifier);
        }
        if ("BANK".equalsIgnoreCase(type)) {
            return new BankEntity(entityId, identifier);
        }
        if ("WEBSITE".equalsIgnoreCase(type)) {
            return new WebsiteEntity(entityId, identifier);
        }
        return null;
    }

    /**
     * Finds an existing entity with the same normalised identifier,
     * comparing within the same entity type so a phone number and a
     * bank account can never match each other. The candidate's own
     * getNormalisedIdentifier() handles type-specific rules (phone
     * country code, URL scheme), so "+6012-345 6789" and
     * "0123456789" are recognised as the same number.
     */
    private Entity findExistingByIdentifier(Entity entity) {
        int entityCount = fileManager.getEntityCount();
        for (int i = 0; i < entityCount; i++) {
            Entity existing = fileManager.getEntity(i);
            if (existing.getEntityType().equals(entity.getEntityType())
                    && existing.getIdentifier() != null
                    && entity.getIdentifier() != null
                    && existing.getNormalisedIdentifier().equals(entity.getNormalisedIdentifier())) {
                return existing;
            }
        }
        return null;
    }

    /**
     * The entity's identifier in storage form: normalised by the
     * entity itself (phones to local digits, websites to bare
     * domains) so files hold one canonical form per identifier.
     */
    private String normaliseForStorage(Entity e) {
        return e.getNormalisedIdentifier();
    }
}
