package scamshield.model;

/**
 * An emergency-mode incident record. Stores the triage answers,
 * checklist progress and a summary — not the entire AI conversation.
 *
 * Fixed-size answer and checklist arrays are used (plain arrays with
 * separate counters, per the coursework constraints).
 */
public class Incident {

    /** Number of triage questions in the emergency assessment. */
    public static final int QUESTION_COUNT = 4;

    /** Number of steps in the emergency action checklist. */
    public static final int CHECKLIST_SIZE = 8;

    private String incidentId;
    private String incidentDate;
    private String urgencyLevel;
    private String[] answers;
    private String[] actionsTaken;
    private String incidentSummary;

    public Incident() {
        this.answers = new String[QUESTION_COUNT];
        this.actionsTaken = new String[CHECKLIST_SIZE];
        for (int i = 0; i < CHECKLIST_SIZE; i++) {
            actionsTaken[i] = "PENDING";
        }
        this.urgencyLevel = "CAUTION";
    }

    /**
     * @param incidentId    unique incident id, e.g. "I001"
     * @param incidentDate  ISO-formatted date/time string
     * @param urgencyLevel  CRITICAL, HIGH or CAUTION
     */
    public Incident(String incidentId, String incidentDate, String urgencyLevel) {
        this();
        this.incidentId = incidentId;
        this.incidentDate = incidentDate;
        this.urgencyLevel = urgencyLevel;
    }

    /**
     * Records the answer to one triage question.
     *
     * @param index  question index (0-based)
     * @param answer the recorded answer, e.g. "YES"
     * @return true if recorded; false if the index is out of range
     */
    public boolean updateAnswer(int index, String answer) {
        if (index < 0 || index >= QUESTION_COUNT) {
            return false;
        }
        answers[index] = answer;
        return true;
    }

    /**
     * Updates the completion status of one checklist action.
     *
     * @param index  checklist index (0-based)
     * @param status DONE or PENDING
     * @return true if updated; false if the index is out of range
     */
    public boolean updateAction(int index, String status) {
        if (index < 0 || index >= CHECKLIST_SIZE) {
            return false;
        }
        actionsTaken[index] = status;
        return true;
    }

    /**
     * @param index question index (0-based)
     * @return the recorded answer, or null if unanswered/out of range.
     */
    public String getAnswer(int index) {
        if (index < 0 || index >= QUESTION_COUNT) {
            return null;
        }
        return answers[index];
    }

    /**
     * @param index checklist index (0-based)
     * @return the action status, or null if out of range.
     */
    public String getActionTaken(int index) {
        if (index < 0 || index >= CHECKLIST_SIZE) {
            return null;
        }
        return actionsTaken[index];
    }

    /**
     * @return the answers as a semicolon-joined string.
     */
    public String answersAsString() {
        return joinNonEmpty(answers);
    }

    /**
     * @return the checklist statuses as a semicolon-joined string.
     */
    public String actionsAsString() {
        String joined = "";
        for (int i = 0; i < CHECKLIST_SIZE; i++) {
            if (i > 0) {
                joined = joined + ";";
            }
            joined = joined + (actionsTaken[i] == null ? "PENDING" : actionsTaken[i]);
        }
        return joined;
    }

    /**
     * Replaces the answers array from a semicolon-separated string.
     */
    public void setAnswersFromString(String joined) {
        if (joined == null || joined.isEmpty()) {
            return;
        }
        String[] parts = joined.split(";");
        for (int i = 0; i < parts.length && i < QUESTION_COUNT; i++) {
            answers[i] = parts[i];
        }
    }

    /**
     * Replaces the checklist statuses from a semicolon-separated string.
     */
    public void setActionsFromString(String joined) {
        if (joined == null || joined.isEmpty()) {
            return;
        }
        String[] parts = joined.split(";");
        for (int i = 0; i < parts.length && i < CHECKLIST_SIZE; i++) {
            actionsTaken[i] = parts[i];
        }
    }

    private String joinNonEmpty(String[] values) {
        String joined = "";
        for (int i = 0; i < values.length; i++) {
            if (values[i] != null) {
                if (!joined.isEmpty()) {
                    joined = joined + ";";
                }
                joined = joined + values[i];
            }
        }
        return joined;
    }

    /**
     * @return a one-line summary for console display.
     */
    @Override
    public String toString() {
        return incidentId + " [" + urgencyLevel + "] " + incidentDate
                + " - " + incidentSummary;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    public String getIncidentDate() {
        return incidentDate;
    }

    public void setIncidentDate(String incidentDate) {
        this.incidentDate = incidentDate;
    }

    public String getUrgencyLevel() {
        return urgencyLevel;
    }

    public void setUrgencyLevel(String urgencyLevel) {
        this.urgencyLevel = urgencyLevel;
    }

    public String getIncidentSummary() {
        return incidentSummary;
    }

    public void setIncidentSummary(String incidentSummary) {
        this.incidentSummary = incidentSummary;
    }
}
