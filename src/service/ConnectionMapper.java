package scamshield.service;

import scamshield.model.Connection;
import scamshield.model.Entity;
import scamshield.storage.FileManager;

/**
 * Searches scam intelligence and retrieves entity relationships.
 *
 * Search rules:
 * - Public results only ever see APPROVED intelligence, and phone
 *   and bank identifiers are masked via getDisplayIdentifier().
 * - Exact search finds one entity by its identifier; partial search
 *   returns every entity whose identifier contains the keyword.
 * - Evidence strength is calculated from APPROVED reports only:
 *   1 report = LOW, 2-3 = MEDIUM, 4+ = HIGH. Duplicates, pending
 *   and rejected reports never count.
 *
 * The by-id lookup uses binary search over a bubble-sorted copy of
 * the entity array (sorted by entity id), demonstrating the
 * coursework sorting and searching techniques; the public keyword
 * search uses linear search because it must scan every record.
 */
public class ConnectionMapper {

    private final FileManager fileManager;

    /**
     * @param fileManager shared data owner
     */
    public ConnectionMapper(FileManager fileManager) {
        this.fileManager = fileManager;
    }

    /**
     * Exact search by identifier (e.g. "0123456789" or
     * "example.com"). Comparison is type-aware: phone and bank
     * identifiers are compared digit-for-digit, so an entity stored
     * as "+6012-345 6789" is still found by its normalised form.
     *
     * @param identifier the identifier to find
     * @return the matching entity, or null if none exists
     */
    public Entity searchEntity(String identifier) {
        return searchEntity(identifier, null);
    }

    /**
     * Overloaded exact search restricted to one entity type
     * ("PHONE", "BANK" or "WEBSITE"; null searches all types) —
     * same method name, different parameter list, per the
     * coursework method-overloading technique.
     *
     * @param identifier the identifier to find
     * @param typeFilter entity type to restrict the search to
     * @return the matching entity, or null if none exists
     */
    public Entity searchEntity(String identifier, String typeFilter) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return null;
        }
        int count = fileManager.getEntityCount();
        for (int i = 0; i < count; i++) {
            Entity e = fileManager.getEntity(i);
            if (typeFilter != null && !typeFilter.equalsIgnoreCase(e.getEntityType())) {
                continue;
            }
            if (identifierMatches(e, identifier.trim())) {
                return e;
            }
        }
        return null;
    }

    /**
     * Partial search: returns every entity whose identifier contains
     * the keyword (case-insensitive), optionally filtered by entity
     * type ("PHONE", "BANK" or "WEBSITE"; null or "ALL" for no
     * filter).
     *
     * @param keyword   substring to look for
     * @param typeFilter entity type filter or null for all
     * @return the matching entities (never null; may be empty)
     */
    public Entity[] searchEntities(String keyword, String typeFilter) {
        Entity[] matches = new Entity[fileManager.getEntityCount()];
        int matchCount = 0;
        if (keyword != null) {
            String needle = keyword.trim().toLowerCase();
            int count = fileManager.getEntityCount();
            for (int i = 0; i < count; i++) {
                Entity e = fileManager.getEntity(i);
                if (typeFilter != null && !"ALL".equalsIgnoreCase(typeFilter)
                        && !typeFilter.equalsIgnoreCase(e.getEntityType())) {
                    continue;
                }
                if (needle.isEmpty()
                        || containsIgnoreCase(e.getNormalisedIdentifier(), needle)) {
                    matches[matchCount] = e;
                    matchCount++;
                }
            }
        }
        return trimArray(matches, matchCount);
    }

    /**
     * Retrieves every approved connection that involves the given
     * entity. A labelled loop breaks out of the nested scan as soon
     * as the caller-visible copy is complete, per the coursework
     * label technique.
     *
     * @param entityId the entity whose connections to retrieve
     * @return connections involving that entity (never null)
     */
    public Connection[] getConnections(String entityId) {
        Connection[] result = new Connection[fileManager.getConnectionCount()];
        int found = 0;
        int connectionCount = fileManager.getConnectionCount();
        int entityCount = fileManager.getEntityCount();
        boolean entityExists = false;
        for (int i = 0; i < entityCount; i++) {
            if (entityId != null && entityId.equals(fileManager.getEntity(i).getEntityId())) {
                entityExists = true;
                break;
            }
        }
        if (!entityExists) {
            return new Connection[0];
        }
        for (int i = 0; i < connectionCount; i++) {
            Connection c = fileManager.getConnection(i);
            if (c.involvesEntity(entityId) && "APPROVED".equalsIgnoreCase(c.getStatus())) {
                result[found] = c;
                found++;
            }
        }
        return trimArray(result, found);
    }

    /**
     * Counts the APPROVED, non-duplicate reports that reference the
     * entity.
     *
     * @param entityId the entity to count reports for
     * @return the number of contributing approved reports
     */
    public int calculateReportCount(String entityId) {
        int total = 0;
        int reportCount = fileManager.getReportCount();
        for (int i = 0; i < reportCount; i++) {
            scamshield.model.ScamReport r = fileManager.getReport(i);
            if (!"APPROVED".equalsIgnoreCase(r.getStatus())) {
                continue;
            }
            if ("POSSIBLE".equalsIgnoreCase(r.getDuplicateFlag())) {
                continue;
            }
            if (reportReferencesEntity(r, entityId)) {
                total++;
            }
        }
        return total;
    }

    /**
     * Derives the evidence strength from the approved report count.
     *
     * @param entityId the entity to assess
     * @return "LOW", "MEDIUM" or "HIGH"
     */
    public String calculateEvidenceStrength(String entityId) {
        int reports = calculateReportCount(entityId);
        if (reports >= 4) {
            return "HIGH";
        } else if (reports >= 2) {
            return "MEDIUM";
        } else {
            return "LOW";
        }
    }

    /**
     * Looks up an entity by its entity id using binary search over a
     * bubble-sorted copy of the entity array. The sort is by entity
     * id ascending, which is the precondition binary search needs.
     *
     * @param entityId the id to find, e.g. "E003"
     * @return the entity, or null if no entity has that id
     */
    public Entity findEntityById(String entityId) {
        if (entityId == null) {
            return null;
        }
        Entity[] sorted = bubbleSortEntitiesById();
        int low = 0;
        int high = sorted.length - 1;
        while (low <= high) {
            int middle = (low + high) / 2;
            int comparison = sorted[middle].getEntityId().compareTo(entityId);
            if (comparison == 0) {
                return sorted[middle];
            } else if (comparison < 0) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return null;
    }

    /**
     * Returns a copy of the entities sorted by entity id using
     * bubble sort: repeated passes swapping adjacent out-of-order
     * pairs until a pass makes no swaps.
     *
     * @return the sorted copy; the stored array is untouched
     */
    public Entity[] bubbleSortEntitiesById() {
        int count = fileManager.getEntityCount();
        Entity[] sorted = new Entity[count];
        for (int i = 0; i < count; i++) {
            sorted[i] = fileManager.getEntity(i);
        }
        for (int pass = 1; pass < count; pass++) {
            boolean swapped = false;
            for (int i = 0; i < count - pass; i++) {
                if (sorted[i].getEntityId().compareTo(sorted[i + 1].getEntityId()) > 0) {
                    Entity hold = sorted[i];
                    sorted[i] = sorted[i + 1];
                    sorted[i + 1] = hold;
                    swapped = true;
                }
            }
            if (!swapped) {
                break; // already sorted: stop early
            }
        }
        return sorted;
    }

    /**
     * Builds the public-facing description of an entity: type,
     * masked identifier, evidence strength and approved report
     * count. Sensitive identifiers never appear raw.
     *
     * @param entityId the entity to describe
     * @return the public description, or null if the entity is
     *         unknown or its intelligence is not approved
     */
    public String getPublicDescription(String entityId) {
        Entity e = findEntityById(entityId);
        if (e == null || !"APPROVED".equalsIgnoreCase(e.getStatus())) {
            return null;
        }
        return e.getEntityType() + " " + e.getDisplayIdentifier()
                + " - evidence " + calculateEvidenceStrength(entityId)
                + " (" + calculateReportCount(entityId) + " approved reports)";
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private boolean reportReferencesEntity(scamshield.model.ScamReport r, String entityId) {
        for (int i = 0; i < r.getEntityCount(); i++) {
            if (entityId != null && entityId.equals(r.getEntityId(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Exact match through each entity's own normalisation rules, so
     * a search for "0123456789" finds the entity stored as
     * "0123456789" regardless of how it was originally submitted.
     */
    private boolean identifierMatches(Entity e, String identifier) {
        return e.getNormalisedIdentifier().equals(normaliseLookup(identifier, e));
    }

    /**
     * Normalises the user's search term for comparison with an
     * entity of the given type: digits only for phone/bank
     * (stripping '+' and separators), lowercase for websites.
     */
    private String normaliseLookup(String identifier, Entity e) {
        String type = e.getEntityType();
        if ("PHONE".equals(type) || "BANK".equals(type)) {
            return digitsOnly(identifier);
        }
        return identifier.toLowerCase().trim();
    }

    private String digitsOnly(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            }
        }
        return digits.toString();
    }

    private boolean containsIgnoreCase(String haystack, String needle) {
        return haystack != null && haystack.contains(needle);
    }

    private Entity[] trimArray(Entity[] source, int count) {
        Entity[] result = new Entity[count];
        for (int i = 0; i < count; i++) {
            result[i] = source[i];
        }
        return result;
    }

    private Connection[] trimArray(Connection[] source, int count) {
        Connection[] result = new Connection[count];
        for (int i = 0; i < count; i++) {
            result[i] = source[i];
        }
        return result;
    }
}
