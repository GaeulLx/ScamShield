package scamshield.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Random;

import scamshield.model.AuthenticationException;
import scamshield.model.Connection;
import scamshield.model.Entity;
import scamshield.model.ReportNotFoundException;
import scamshield.model.ScamReport;
import scamshield.model.StorageException;
import scamshield.storage.ConfigManager;
import scamshield.storage.FileManager;

/**
 * Administrator authentication, session management and report
 * moderation.
 *
 * Sessions use a random token (Random class, per the coursework)
 * held in memory; every protected operation revalidates the token,
 * so hiding the admin UI in the frontend alone never grants
 * access.
 *
 * Passwords are stored as SHA-256(salt + password) hex in
 * config.txt. This is prototype-grade, not production-grade,
 * hashing — documented deliberately in the README.
 *
 * Approving a report only creates connections the administrator
 * explicitly selected, and both entities must belong to the report.
 */
public class AdminManager {

    /** One active administrator session for the prototype. */
    private static String activeSessionToken = null;

    private static final String SESSION_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int SESSION_TOKEN_LENGTH = 32;

    private final ConfigManager configManager;
    private final FileManager fileManager;
    private final ReportManager reportManager;
    private final Random random = new Random();

    /**
     * @param configManager source of admin credentials
     * @param fileManager   shared data owner
     * @param reportManager report lookup and id generation
     */
    public AdminManager(ConfigManager configManager, FileManager fileManager,
                        ReportManager reportManager) {
        this.configManager = configManager;
        this.fileManager = fileManager;
        this.reportManager = reportManager;
    }

    // ------------------------------------------------------------------
    // Authentication
    // ------------------------------------------------------------------

    /**
     * Authenticates an administrator and opens a session.
     *
     * Precondition: configuration has been loaded.
     *
     * @param username the administrator username
     * @param password the plain-text password
     * @return a session token for subsequent protected calls
     * @throws AuthenticationException on wrong credentials or when
     *                                 no credentials are configured
     */
    public String authenticate(String username, String password)
            throws AuthenticationException {
        if (username == null || password == null) {
            throw new AuthenticationException("Username and password are required.");
        }
        String configuredUser = configManager.getAdminUsername();
        String configuredHash = configManager.getAdminPasswordHash();
        String salt = configManager.getAdminSalt();
        if (configuredHash == null || configuredHash.isEmpty()
                || configuredHash.startsWith("REPLACE_")) {
            throw new AuthenticationException(
                    "Administrator credentials are not configured in config.txt.");
        }
        if (!username.equals(configuredUser)
                || !hashPassword(salt, password).equals(configuredHash)) {
            throw new AuthenticationException("Invalid administrator credentials.");
        }
        activeSessionToken = generateSessionToken();
        return activeSessionToken;
    }

    /**
     * @param sessionToken the token returned by authenticate
     * @return true if the token belongs to the active session
     */
    public boolean validateSession(String sessionToken) {
        return sessionToken != null && sessionToken.equals(activeSessionToken);
    }

    /**
     * Ends the active session.
     *
     * @param sessionToken the token to invalidate
     */
    public void logout(String sessionToken) {
        if (validateSession(sessionToken)) {
            activeSessionToken = null;
        }
    }

    /**
     * Generates a random session token from letters and digits.
     */
    private String generateSessionToken() {
        StringBuilder token = new StringBuilder();
        for (int i = 0; i < SESSION_TOKEN_LENGTH; i++) {
            token.append(SESSION_CHARS.charAt(random.nextInt(SESSION_CHARS.length())));
        }
        return token.toString();
    }

    /**
     * Computes SHA-256(salt + password) as lowercase hex.
     *
     * @param salt     the per-installation salt
     * @param password the plain-text password
     * @return the hex digest, or the empty string on algorithm
     *         unavailability (never a silent match)
     */
    public String hashPassword(String salt, String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String input = (salt == null ? "" : salt) + (password == null ? "" : password);
            byte[] hash = digest.digest(input.getBytes());
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < hash.length; i++) {
                String digits = Integer.toHexString(hash[i] & 0xFF);
                if (digits.length() < 2) {
                    hex.append('0');
                }
                hex.append(digits);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------
    // Moderation
    // ------------------------------------------------------------------

    /**
     * Approves a report and stores the administrator-selected
     * evidence-supported connections. Every pair must reference two
     * entities that both appear in the report; unsupported pairs are
     * rejected, so appearing together in a report never
     * automatically connects entities.
     *
     * Precondition: the session token is valid.
     *
     * @param sessionToken the caller's session token
     * @param reportId     the report to approve
     * @param entityPairs  the entity pairs to connect, each a
     *                     two-element String array
     * @throws AuthenticationException on an invalid session
     * @throws ReportNotFoundException if the report does not exist
     * @throws StorageException if persistence fails
     * @throws IllegalArgumentException when a pair references an
     *                                  entity not in the report
     */
    public void approveReport(String sessionToken, String reportId, String[][] entityPairs)
            throws AuthenticationException, ReportNotFoundException, StorageException {
        requireValidSession(sessionToken);
        ScamReport report = reportManager.findReport(reportId);
        if ("APPROVED".equalsIgnoreCase(report.getStatus())) {
            throw new IllegalArgumentException("Report " + reportId + " is already approved.");
        }
        if (entityPairs != null) {
            for (int p = 0; p < entityPairs.length; p++) {
                String id1 = entityPairs[p][0];
                String id2 = entityPairs[p][1];
                if (id1.equals(id2)) {
                    throw new IllegalArgumentException(
                            "A connection needs two different entities; " + id1
                            + " cannot connect to itself.");
                }
                if (!reportReferences(report, id1) || !reportReferences(report, id2)) {
                    throw new IllegalArgumentException(
                            "Pair " + id1 + "/" + id2 + " is not supported by report "
                                    + reportId + ".");
                }
                fileManager.addConnection(new Connection(
                        reportManager.nextConnectionId(), id1, id2, reportId,
                        "APPROVED", reportManager.now().substring(0, 10)));
            }
        }
        report.setStatus("APPROVED");
        for (int i = 0; i < report.getEntityCount(); i++) {
            Entity e = findEntityById(report.getEntityId(i));
            if (e != null) {
                e.setStatus("APPROVED");
            }
        }
        fileManager.saveConnections();
        fileManager.saveEntities();
        fileManager.saveReports();
    }

    /**
     * Rejects a report: it is excluded from public results and its
     * associated connections are removed so no rejected evidence
     * stays publicly visible.
     *
     * Precondition: the session token is valid.
     *
     * @param sessionToken the caller's session token
     * @param reportId     the report to reject
     * @throws AuthenticationException on an invalid session
     * @throws ReportNotFoundException if the report does not exist
     * @throws StorageException if persistence fails
     */
    public void rejectReport(String sessionToken, String reportId)
            throws AuthenticationException, ReportNotFoundException, StorageException {
        requireValidSession(sessionToken);
        ScamReport report = reportManager.findReport(reportId);
        report.setStatus("REJECTED");
        removeConnectionsForReport(reportId);
        fileManager.saveConnections();
        fileManager.saveReports();
    }

    /**
     * Moderation statistics matrix: rows are entity types (PHONE,
     * BANK, WEBSITE) and columns are report statuses (PENDING,
     * APPROVED, REJECTED). Demonstrates the coursework
     * two-dimensional array technique.
     *
     * Precondition: the session token is valid.
     *
     * @param sessionToken the caller's session token
     * @return a 3x3 count matrix
     * @throws AuthenticationException on an invalid session
     */
    public int[][] getModerationStatistics(String sessionToken)
            throws AuthenticationException {
        requireValidSession(sessionToken);
        int[][] stats = new int[3][3];
        int entityCount = fileManager.getEntityCount();
        for (int i = 0; i < entityCount; i++) {
            Entity e = fileManager.getEntity(i);
            int row = typeRow(e.getEntityType());
            int column = statusColumn(e.getStatus());
            stats[row][column]++;
        }
        return stats;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void requireValidSession(String sessionToken) throws AuthenticationException {
        if (!validateSession(sessionToken)) {
            throw new AuthenticationException("A valid administrator session is required.");
        }
    }

    private boolean reportReferences(ScamReport report, String entityId) {
        for (int i = 0; i < report.getEntityCount(); i++) {
            if (entityId != null && entityId.equals(report.getEntityId(i))) {
                return true;
            }
        }
        return false;
    }

    private Entity findEntityById(String entityId) {
        int entityCount = fileManager.getEntityCount();
        for (int i = 0; i < entityCount; i++) {
            Entity e = fileManager.getEntity(i);
            if (e.getEntityId() != null && e.getEntityId().equals(entityId)) {
                return e;
            }
        }
        return null;
    }

    private void removeConnectionsForReport(String reportId) {
        int count = fileManager.getConnectionCount();
        for (int i = count - 1; i >= 0; i--) {
            Connection c = fileManager.getConnection(i);
            if (reportId != null && reportId.equals(c.getReportId())) {
                fileManager.removeConnection(i);
            }
        }
    }

    private int typeRow(String type) {
        if ("PHONE".equalsIgnoreCase(type)) {
            return 0;
        }
        if ("BANK".equalsIgnoreCase(type)) {
            return 1;
        }
        return 2;
    }

    private int statusColumn(String status) {
        if ("PENDING".equalsIgnoreCase(status)) {
            return 0;
        }
        if ("APPROVED".equalsIgnoreCase(status)) {
            return 1;
        }
        return 2;
    }
}
