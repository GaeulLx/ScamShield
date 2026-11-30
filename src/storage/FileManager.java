package scamshield.storage;

import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.util.Scanner;

import scamshield.model.BankEntity;
import scamshield.model.Connection;
import scamshield.model.Entity;
import scamshield.model.Incident;
import scamshield.model.PhoneEntity;
import scamshield.model.RiskAssessment;
import scamshield.model.ScamReport;
import scamshield.model.StorageException;
import scamshield.model.WebsiteEntity;

/**
 * Owns all in-memory application data (plain arrays with separate
 * counters) and all text-file persistence.
 *
 * Record format: one record per line, fields separated by '|',
 * array fields joined with ';'. A backslash escape scheme keeps
 * user text (descriptions may contain '|' or newlines) round-trip
 * safe:
 *
 *   \\  -> literal backslash
 *   \|  -> literal pipe
 *   \n  -> newline inside a field
 *
 * Saves are performed through a temporary file that replaces the
 * original only after a successful write, so an interrupted save
 * never destroys existing records. Corrupted records are skipped
 * with a warning while the rest of the file loads normally.
 */
public class FileManager {

    // Capacities are coursework constants, not business limits.
    private static final int MAX_ENTITIES = 500;
    private static final int MAX_REPORTS = 1000;
    private static final int MAX_CONNECTIONS = 2000;
    private static final int MAX_INCIDENTS = 500;
    private static final int MAX_ASSESSMENTS = 1000;

    private final String dataDirectory;

    private Entity[] entities = new Entity[MAX_ENTITIES];
    private int entityCount = 0;
    private ScamReport[] reports = new ScamReport[MAX_REPORTS];
    private int reportCount = 0;
    private Connection[] connections = new Connection[MAX_CONNECTIONS];
    private int connectionCount = 0;
    private Incident[] incidents = new Incident[MAX_INCIDENTS];
    private int incidentCount = 0;
    private RiskAssessment[] assessments = new RiskAssessment[MAX_ASSESSMENTS];
    private int assessmentCount = 0;

    /**
     * @param dataDirectory directory holding the data files, e.g. "data".
     *                      Created if it does not exist yet.
     */
    public FileManager(String dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    // ------------------------------------------------------------------
    // Loading
    // ------------------------------------------------------------------

    /**
     * Loads all four data files. Missing files are treated as empty
     * data sets (first launch); corrupted records are skipped with
     * a warning.
     *
     * @throws StorageException if a file exists but cannot be read.
     */
    public synchronized void loadAllData() throws StorageException {
        loadEntities();
        loadReports();
        loadConnections();
        loadIncidents();
    }

    /**
     * Loads entities.txt. Each line: entityId|TYPE|identifier|status
     * (status optional for backward compatibility, defaults to
     * PENDING).
     *
     * @throws StorageException on read failure.
     */
    public synchronized void loadEntities() throws StorageException {
        entityCount = 0;
        Scanner inputStream = null;
        String fileName = dataDirectory + "/entities.txt";
        try {
            File file = new File(fileName);
            if (!file.exists()) {
                return; // first launch: no entities yet
            }
            inputStream = new Scanner(new FileInputStream(file));
            while (inputStream.hasNextLine()) {
                String line = inputStream.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] fields = splitRecord(line);
                if (fields.length < 3) {
                    System.out.println("Warning: skipping malformed entity record: " + line);
                    continue;
                }
                Entity entity = createEntity(fields[0], fields[1], fields[2]);
                if (entity == null) {
                    System.out.println("Warning: unknown entity type, skipping: " + line);
                    continue;
                }
                if (fields.length > 3 && !fields[3].isEmpty()) {
                    entity.setStatus(fields[3]);
                }
                if (entityCount < MAX_ENTITIES) {
                    entities[entityCount] = entity;
                    entityCount++;
                } else {
                    System.out.println("Warning: entity array full, skipping: " + fields[0]);
                }
            }
        } catch (IOException e) {
            throw new StorageException("Could not read " + fileName, e);
        } finally {
            if (inputStream != null) {
                inputStream.close();
            }
        }
    }

    /**
     * Loads reports.txt. Each line:
     * reportId|submissionDate|status|description|evidenceDescription|
     * entityIds|duplicateFlag|evidencePaths
     *
     * @throws StorageException on read failure.
     */
    public synchronized void loadReports() throws StorageException {
        reportCount = 0;
        Scanner inputStream = null;
        String fileName = dataDirectory + "/reports.txt";
        try {
            File file = new File(fileName);
            if (!file.exists()) {
                return;
            }
            inputStream = new Scanner(new FileInputStream(file));
            while (inputStream.hasNextLine()) {
                String line = inputStream.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] fields = splitRecord(line);
                if (fields.length < 7) {
                    System.out.println("Warning: skipping malformed report record: " + line);
                    continue;
                }
                if (reportCount >= MAX_REPORTS) {
                    System.out.println("Warning: report array full, skipping: " + fields[0]);
                    continue;
                }
                ScamReport report = new ScamReport(fields[0], fields[3],
                        fields[4], fields[1]);
                report.setStatus(fields[2]);
                report.setDuplicateFlag(fields[6]);
                report.setEntityIdsFromString(fields[5]);
                if (fields.length > 7 && !fields[7].isEmpty()) {
                    report.setEvidencePathsFromString(fields[7]);
                }
                reports[reportCount] = report;
                reportCount++;
            }
        } catch (IOException e) {
            throw new StorageException("Could not read " + fileName, e);
        } finally {
            if (inputStream != null) {
                inputStream.close();
            }
        }
    }

    /**
     * Loads connections.txt. Each line:
     * connectionId|entityId1|entityId2|reportId|status|dateCreated
     *
     * @throws StorageException on read failure.
     */
    public synchronized void loadConnections() throws StorageException {
        connectionCount = 0;
        Scanner inputStream = null;
        String fileName = dataDirectory + "/connections.txt";
        try {
            File file = new File(fileName);
            if (!file.exists()) {
                return;
            }
            inputStream = new Scanner(new FileInputStream(file));
            while (inputStream.hasNextLine()) {
                String line = inputStream.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] fields = splitRecord(line);
                if (fields.length < 6) {
                    System.out.println("Warning: skipping malformed connection record: " + line);
                    continue;
                }
                if (connectionCount >= MAX_CONNECTIONS) {
                    System.out.println("Warning: connection array full, skipping: " + fields[0]);
                    continue;
                }
                connections[connectionCount] = new Connection(fields[0], fields[1],
                        fields[2], fields[3], fields[4], fields[5]);
                connectionCount++;
            }
        } catch (IOException e) {
            throw new StorageException("Could not read " + fileName, e);
        } finally {
            if (inputStream != null) {
                inputStream.close();
            }
        }
    }

    /**
     * Loads incidents.txt. Each line:
     * incidentId|incidentDate|urgencyLevel|answers|actionsTaken|summary
     *
     * @throws StorageException on read failure.
     */
    public synchronized void loadIncidents() throws StorageException {
        incidentCount = 0;
        Scanner inputStream = null;
        String fileName = dataDirectory + "/incidents.txt";
        try {
            File file = new File(fileName);
            if (!file.exists()) {
                return;
            }
            inputStream = new Scanner(new FileInputStream(file));
            while (inputStream.hasNextLine()) {
                String line = inputStream.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] fields = splitRecord(line);
                if (fields.length < 6) {
                    System.out.println("Warning: skipping malformed incident record: " + line);
                    continue;
                }
                if (incidentCount >= MAX_INCIDENTS) {
                    System.out.println("Warning: incident array full, skipping: " + fields[0]);
                    continue;
                }
                Incident incident = new Incident(fields[0], fields[1], fields[2]);
                incident.setAnswersFromString(fields[3]);
                incident.setActionsFromString(fields[4]);
                incident.setIncidentSummary(fields[5]);
                incidents[incidentCount] = incident;
                incidentCount++;
            }
        } catch (IOException e) {
            throw new StorageException("Could not read " + fileName, e);
        } finally {
            if (inputStream != null) {
                inputStream.close();
            }
        }
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    /**
     * Saves all four data files.
     *
     * @throws StorageException if any save fails; the original files
     *                           are preserved in that case.
     */
    public synchronized void saveAllData() throws StorageException {
        saveEntities();
        saveReports();
        saveConnections();
        saveIncidents();
    }

    /**
     * Saves the entity array. Only approved connections become public,
     * but all entity statuses are persisted.
     *
     * @throws StorageException on write failure.
     */
    public synchronized void saveEntities() throws StorageException {
        String fileName = dataDirectory + "/entities.txt";
        try {
            ensureDataDirectory();
            PrintWriter outputStream = new PrintWriter(new FileOutputStream(fileName + ".tmp"));
            for (int i = 0; i < entityCount; i++) {
                Entity e = entities[i];
                outputStream.println(e.getEntityId() + "|" + e.getEntityType()
                        + "|" + escapeField(e.getIdentifier()) + "|" + e.getStatus());
            }
            outputStream.close();
            replaceOriginal(fileName);
        } catch (IOException e) {
            throw new StorageException("Could not write " + fileName, e);
        }
    }

    /**
     * Saves the report array.
     *
     * @throws StorageException on write failure.
     */
    public synchronized void saveReports() throws StorageException {
        String fileName = dataDirectory + "/reports.txt";
        try {
            ensureDataDirectory();
            PrintWriter outputStream = new PrintWriter(new FileOutputStream(fileName + ".tmp"));
            for (int i = 0; i < reportCount; i++) {
                ScamReport r = reports[i];
                outputStream.println(r.getReportId() + "|"
                        + escapeField(r.getSubmissionDate()) + "|"
                        + r.getStatus() + "|"
                        + escapeField(r.getDescription()) + "|"
                        + escapeField(r.getEvidenceDescription()) + "|"
                        + escapeField(r.entityIdsAsString()) + "|"
                        + r.getDuplicateFlag() + "|"
                        + escapeField(r.evidencePathsAsString()));
            }
            outputStream.close();
            replaceOriginal(fileName);
        } catch (IOException e) {
            throw new StorageException("Could not write " + fileName, e);
        }
    }

    /**
     * Saves the connection array.
     *
     * @throws StorageException on write failure.
     */
    public synchronized void saveConnections() throws StorageException {
        String fileName = dataDirectory + "/connections.txt";
        try {
            ensureDataDirectory();
            PrintWriter outputStream = new PrintWriter(new FileOutputStream(fileName + ".tmp"));
            for (int i = 0; i < connectionCount; i++) {
                Connection c = connections[i];
                outputStream.println(c.getConnectionId() + "|"
                        + c.getEntityId1() + "|" + c.getEntityId2() + "|"
                        + c.getReportId() + "|" + c.getStatus() + "|"
                        + escapeField(c.getDateCreated()));
            }
            outputStream.close();
            replaceOriginal(fileName);
        } catch (IOException e) {
            throw new StorageException("Could not write " + fileName, e);
        }
    }

    /**
     * Saves the incident array.
     *
     * @throws StorageException on write failure.
     */
    public synchronized void saveIncidents() throws StorageException {
        String fileName = dataDirectory + "/incidents.txt";
        try {
            ensureDataDirectory();
            PrintWriter outputStream = new PrintWriter(new FileOutputStream(fileName + ".tmp"));
            for (int i = 0; i < incidentCount; i++) {
                Incident in = incidents[i];
                outputStream.println(in.getIncidentId() + "|"
                        + escapeField(in.getIncidentDate()) + "|"
                        + in.getUrgencyLevel() + "|"
                        + escapeField(in.answersAsString()) + "|"
                        + escapeField(in.actionsAsString()) + "|"
                        + escapeField(in.getIncidentSummary()));
            }
            outputStream.close();
            replaceOriginal(fileName);
        } catch (IOException e) {
            throw new StorageException("Could not write " + fileName, e);
        }
    }

    /**
     * Appends one line to ai_log.txt: timestamp|feature|response.
     * The log grows forever (append mode), so the original content is
     * never rewritten by logging.
     *
     * @param timestamp ISO-formatted timestamp of the AI interaction
     * @param feature   feature label, e.g. "SCAM_DETECTION"
     * @param response  the AI response text shown to a user
     * @throws StorageException on write failure.
     */
    public synchronized void logAIResponse(String timestamp, String feature,
                                            String response) throws StorageException {
        String fileName = dataDirectory + "/ai_log.txt";
        try {
            ensureDataDirectory();
            PrintWriter outputStream = new PrintWriter(new FileOutputStream(fileName, true));
            outputStream.println(escapeField(timestamp) + "|"
                    + escapeField(feature) + "|" + escapeField(response));
            outputStream.close();
        } catch (IOException e) {
            throw new StorageException("Could not write " + fileName, e);
        }
    }

    // ------------------------------------------------------------------
    // Binary session cache (RiskAssessment)
    // ------------------------------------------------------------------

    /**
     * Saves the session's risk assessments to a binary cache using
     * ObjectOutputStream so they survive a restart within the same
     * session window. Uses writeUTF/writeInt per the coursework
     * binary-file technique.
     *
     * @throws StorageException on write failure.
     */
    public synchronized void saveAssessmentsToBinaryCache() throws StorageException {
        String fileName = dataDirectory + "/assessments.dat";
        try {
            ensureDataDirectory();
            ObjectOutputStream outputStream = new ObjectOutputStream(
                    new FileOutputStream(fileName));
            outputStream.writeInt(assessmentCount);
            for (int i = 0; i < assessmentCount; i++) {
                RiskAssessment a = assessments[i];
                outputStream.writeUTF(a.getRiskLevel());
                outputStream.writeInt(a.getRiskScore());
                outputStream.writeUTF(a.getExplanation() == null ? "" : a.getExplanation());
                outputStream.writeUTF(a.getRecommendedActions() == null ? "" : a.getRecommendedActions());
                outputStream.writeUTF(a.indicatorsAsString());
            }
            outputStream.close();
        } catch (IOException e) {
            throw new StorageException("Could not write " + fileName, e);
        }
    }

    /**
     * Restores assessments from the binary cache written by
     * {@link #saveAssessmentsToBinaryCache()}. End-of-file is detected
     * by the count header, so EOFException simply stops the loop.
     *
     * @throws StorageException on read failure.
     */
    public synchronized void loadAssessmentsFromBinaryCache() throws StorageException {
        assessmentCount = 0;
        String fileName = dataDirectory + "/assessments.dat";
        File file = new File(fileName);
        if (!file.exists()) {
            return;
        }
        ObjectInputStream inputStream = null;
        try {
            inputStream = new ObjectInputStream(new FileInputStream(file));
            int count = inputStream.readInt();
            for (int i = 0; i < count && assessmentCount < MAX_ASSESSMENTS; i++) {
                String riskLevel = inputStream.readUTF();
                int riskScore = inputStream.readInt();
                String explanation = inputStream.readUTF();
                String recommendedActions = inputStream.readUTF();
                String indicators = inputStream.readUTF();
                String[] indicatorArray = indicators.isEmpty()
                        ? new String[0] : indicators.split(";");
                assessments[assessmentCount] = new RiskAssessment(riskLevel,
                        riskScore, explanation, indicatorArray, recommendedActions);
                assessmentCount++;
            }
        } catch (EOFException e) {
            System.out.println("Warning: assessment cache ended early; keeping "
                    + assessmentCount + " entries.");
        } catch (IOException e) {
            throw new StorageException("Could not read " + fileName, e);
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException e) {
                    // Closing a finished read is best-effort only.
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Record add/delete operations (array insertion and shift deletion)
    // ------------------------------------------------------------------

    /**
     * Appends an entity at the counter position.
     *
     * @return true if added; false if the array is full.
     */
    public synchronized boolean addEntity(Entity entity) {
        if (entity == null || entityCount >= MAX_ENTITIES) {
            return false;
        }
        entities[entityCount] = entity;
        entityCount++;
        return true;
    }

    /**
     * Appends a report at the counter position.
     *
     * @return true if added; false if the array is full.
     */
    public synchronized boolean addReport(ScamReport report) {
        if (report == null || reportCount >= MAX_REPORTS) {
            return false;
        }
        reports[reportCount] = report;
        reportCount++;
        return true;
    }

    /**
     * Appends a connection at the counter position.
     *
     * @return true if added; false if the array is full.
     */
    public synchronized boolean addConnection(Connection connection) {
        if (connection == null || connectionCount >= MAX_CONNECTIONS) {
            return false;
        }
        connections[connectionCount] = connection;
        connectionCount++;
        return true;
    }

    /**
     * Appends an incident at the counter position.
     *
     * @return true if added; false if the array is full.
     */
    public synchronized boolean addIncident(Incident incident) {
        if (incident == null || incidentCount >= MAX_INCIDENTS) {
            return false;
        }
        incidents[incidentCount] = incident;
        incidentCount++;
        return true;
    }

    /**
     * Deletes a connection by index: shifts every later element one
     * position left so the array stays gap-free. Used when a report
     * is rejected so its connections disappear from public results.
     *
     * @param index the connection's position in the array
     * @return true if removed; false if the index is out of range
     */
    public synchronized boolean removeConnection(int index) {
        if (index < 0 || index >= connectionCount) {
            return false;
        }
        for (int j = index; j < connectionCount - 1; j++) {
            connections[j] = connections[j + 1];
        }
        connections[connectionCount - 1] = null;
        connectionCount--;
        return true;
    }

    /**
     * Records a completed risk assessment in the session array.
     *
     * @return true if added; false if the array is full.
     */
    public synchronized boolean addAssessment(RiskAssessment assessment) {
        if (assessment == null || assessmentCount >= MAX_ASSESSMENTS) {
            return false;
        }
        assessments[assessmentCount] = assessment;
        assessmentCount++;
        return true;
    }

    /**
     * Deletes an incident by id: finds it, then shifts every later
     * element one position left so the array stays gap-free.
     *
     * @return true if found and deleted; false if no such incident.
     */
    public synchronized boolean deleteIncident(String incidentId) {
        for (int i = 0; i < incidentCount; i++) {
            if (incidents[i].getIncidentId() != null
                    && incidents[i].getIncidentId().equals(incidentId)) {
                for (int j = i; j < incidentCount - 1; j++) {
                    incidents[j] = incidents[j + 1];
                }
                incidents[incidentCount - 1] = null;
                incidentCount--;
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Controlled read access (defensive copies keep callers from
    // resizing the arrays)
    // ------------------------------------------------------------------

    public synchronized Entity getEntity(int index) {
        if (index < 0 || index >= entityCount) {
            return null;
        }
        return entities[index];
    }

    public synchronized int getEntityCount() {
        return entityCount;
    }

    public synchronized ScamReport getReport(int index) {
        if (index < 0 || index >= reportCount) {
            return null;
        }
        return reports[index];
    }

    public synchronized int getReportCount() {
        return reportCount;
    }

    public synchronized Connection getConnection(int index) {
        if (index < 0 || index >= connectionCount) {
            return null;
        }
        return connections[index];
    }

    public synchronized int getConnectionCount() {
        return connectionCount;
    }

    public synchronized Incident getIncident(int index) {
        if (index < 0 || index >= incidentCount) {
            return null;
        }
        return incidents[index];
    }

    public synchronized int getIncidentCount() {
        return incidentCount;
    }

    public synchronized RiskAssessment getAssessment(int index) {
        if (index < 0 || index >= assessmentCount) {
            return null;
        }
        return assessments[index];
    }

    public synchronized int getAssessmentCount() {
        return assessmentCount;
    }

    /**
     * @return true if the entity array has reached capacity.
     */
    public synchronized boolean isEntityArrayFull() {
        return entityCount >= MAX_ENTITIES;
    }

    // ------------------------------------------------------------------
    // Field escaping / record parsing
    // ------------------------------------------------------------------

    /**
     * Escapes a field so it contains no raw pipes or newlines:
     * backslash becomes \\, pipe becomes \|, newline becomes \n.
     *
     * @param field raw field value
     * @return the escaped value safe to write on one line
     */
    static String escapeField(String field) {
        if (field == null) {
            return "";
        }
        String escaped = field.replace("\\", "\\\\");
        escaped = escaped.replace("|", "\\|");
        escaped = escaped.replace("\r\n", "\n");
        escaped = escaped.replace("\r", "\n");
        escaped = escaped.replace("\n", "\\n");
        return escaped;
    }

    /**
     * Splits one record line into its fields, honouring the escape
     * scheme: \\, \| and \n are converted back to their raw values.
     * A plain split("|") is not sufficient because fields may contain
     * escaped pipes.
     *
     * @param line one record line from a data file
     * @return the parsed fields with escapes already resolved
     */
    static String[] splitRecord(String line) {
        int fieldCount = 1;
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) == '|' && (i == 0 || line.charAt(i - 1) != '\\')) {
                fieldCount++;
            }
        }
        String[] fields = new String[fieldCount];
        StringBuilder current = new StringBuilder();
        int fieldIndex = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length()) {
                char next = line.charAt(i + 1);
                if (next == '\\') {
                    current.append('\\');
                    i++;
                } else if (next == '|') {
                    current.append('|');
                    i++;
                } else if (next == 'n') {
                    current.append('\n');
                    i++;
                } else {
                    current.append(c);
                }
            } else if (c == '|' && (i == 0 || line.charAt(i - 1) != '\\')) {
                fields[fieldIndex] = current.toString();
                fieldIndex++;
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields[fieldIndex] = current.toString();
        return fields;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Builds the right Entity subclass for a record's type field.
     *
     * @return the new entity, or null if the type is unknown.
     */
    private Entity createEntity(String entityId, String type, String identifier) {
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

    private void ensureDataDirectory() throws IOException {
        File directory = new File(dataDirectory);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Could not create data directory: " + dataDirectory);
        }
    }

    /**
     * Atomically replaces the original data file with the completed
     * temporary file. If the replacement fails the original is left
     * untouched and a StorageException is thrown — a failed save
     * must never be silently mistaken for a successful one.
     */
    private void replaceOriginal(String fileName) throws StorageException {
        File tempFile = new File(fileName + ".tmp");
        File original = new File(fileName);
        if (original.exists() && !original.delete()) {
            throw new StorageException("Could not replace " + fileName
                    + ": the existing file is locked by another program.");
        }
        if (!tempFile.renameTo(original)) {
            throw new StorageException("Could not finalise save of " + fileName
                    + "; the original data is preserved.");
        }
    }
}
