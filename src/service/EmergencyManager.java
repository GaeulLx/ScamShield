package scamshield.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import scamshield.ai.AIHelper;
import scamshield.model.Incident;
import scamshield.model.StorageException;
import scamshield.storage.FileManager;

/**
 * Emergency Mode: urgency triage, response guidance, checklist
 * management and incident history.
 *
 * Design rules from the architecture:
 * - ScamShield never assumes the user is already a victim; users
 *   activate Emergency Mode manually or after a high-risk
 *   detection.
 * - Urgency classification is deterministic (Java, not AI): if
 *   multiple conditions apply, the highest urgency takes priority.
 * - The predefined safety instructions remain accessible even when
 *   the AI is unavailable; the AI only adds follow-up guidance.
 * - Incidents store the assessment answers and checklist progress,
 *   not the entire AI conversation.
 */
public class EmergencyManager {

    /** Triage questions asked before any guidance is shown. */
    public static final String[] TRIAGE_QUESTIONS = {
            "Did you transfer money?",
            "Did you share an OTP or banking credentials?",
            "Did you click a suspicious link?",
            "Did you install an unfamiliar application?"
    };

    /**
     * Predefined action checklist. Index order matters: it is the
     * order the user works through, most urgent first.
     */
    public static final String[] CHECKLIST_ACTIONS = {
            "Contact your bank immediately through its official hotline or app",
            "Freeze the affected bank account or card",
            "Change passwords for banking and important accounts",
            "Report to the National Scam Response Centre (NSRC 997)",
            "Check recent transactions for unauthorised activity",
            "Uninstall any suspicious application installed",
            "Screenshot and keep evidence of the messages",
            "Warn family members who may receive the same scam"
    };

    /**
     * Predefined instructions per urgency level — always available,
     * even when the AI is unavailable.
     */
    public static final String[] URGENCY_LEVELS = { "CRITICAL", "HIGH", "CAUTION" };

    private static final String[] PREDEFINED_INSTRUCTIONS = {
            // CRITICAL
            "Act within the hour: money or credentials are exposed. Contact your "
            + "bank's official hotline now and ask to freeze the account, then "
            + "report to NSRC 997. Do not use contact details from the suspicious "
            + "message itself.",
            // HIGH
            "Possible exposure: secure your accounts today. Change banking "
            + "passwords from a trusted device, monitor transactions, and report "
            + "anything unusual to your bank.",
            // CAUTION
            "No interaction detected: stay cautious. Do not reply, click links, "
            + "or send codes. Block the sender and report the message to your "
            + "telecom provider or NSRC 997 if it recurs."
    };

    private final AIHelper aiHelper;
    private final FileManager fileManager;

    /**
     * @param aiHelper    the AI gateway for follow-up guidance (optional at runtime)
     * @param fileManager shared data owner and incident storage
     */
    public EmergencyManager(AIHelper aiHelper, FileManager fileManager) {
        this.aiHelper = aiHelper;
        this.fileManager = fileManager;
    }

    /**
     * Starts a new incident and persists it with the given triage
     * answers.
     *
     * Precondition: answers has exactly four entries ("YES"/"NO",
     * case-insensitive).
     *
     * @param answers the four triage answers in question order
     * @return the created, persisted incident
     * @throws StorageException if the incident cannot be stored
     */
    public Incident startIncident(String[] answers) throws StorageException {
        if (answers == null || answers.length != Incident.QUESTION_COUNT) {
            throw new IllegalArgumentException(
                    "Exactly " + Incident.QUESTION_COUNT + " triage answers are required.");
        }
        Incident incident = new Incident(nextIncidentId(), now(), "CAUTION");
        for (int i = 0; i < answers.length; i++) {
            incident.updateAnswer(i, normaliseAnswer(answers[i]));
        }
        incident.setUrgencyLevel(determineUrgency(answers));
        incident.setIncidentSummary(buildSummary(incident));
        if (!fileManager.addIncident(incident)) {
            throw new StorageException("Incident storage is full; incident not saved.");
        }
        fileManager.saveIncidents();
        return incident;
    }

    /**
     * Deterministic urgency classification from the four triage
     * answers. Priority: CRITICAL over HIGH over CAUTION, because if
     * multiple conditions apply the highest urgency wins.
     *
     * @param answers the four answers ("YES"/"NO")
     * @return CRITICAL, HIGH or CAUTION
     */
    public String determineUrgency(String[] answers) {
        if (answers == null) {
            return "CAUTION";
        }
        // Question order mirrors severity: 0 money transferred, 1
        // credentials shared -> CRITICAL; 2 link clicked, 3 app
        // installed -> HIGH; anything else -> CAUTION.
        if (isYes(answers[0]) || isYes(answers[1])) {
            return "CRITICAL";
        }
        if ((answers.length > 2 && isYes(answers[2]))
                || (answers.length > 3 && isYes(answers[3]))) {
            return "HIGH";
        }
        return "CAUTION";
    }

    /**
     * Generates guidance for an incident: the predefined safety
     * instructions (always present) plus AI follow-up guidance when
     * available. The AI answer is logged because it is shown to the
     * user.
     *
     * @param incident the incident to advise on
     * @return the guidance text to display
     */
    public String generateEmergencyGuidance(Incident incident) {
        String level = incident.getUrgencyLevel();
        int levelIndex = urgencyIndex(level);
        StringBuilder guidance = new StringBuilder();
        guidance.append("[").append(level).append("] ").append(PREDEFINED_INSTRUCTIONS[levelIndex]);
        guidance.append("\n\nYour action checklist:");
        for (int i = 0; i < CHECKLIST_ACTIONS.length; i++) {
            String status = incident.getActionTaken(i);
            guidance.append("\n  ").append(i + 1).append(". [")
                    .append(status == null ? "PENDING" : status).append("] ")
                    .append(CHECKLIST_ACTIONS[i]);
        }

        if (aiHelper != null) {
            try {
                String prompt = "A scam emergency in Malaysia. User answers - money transferred: "
                        + incident.getAnswer(0) + ", credentials shared: " + incident.getAnswer(1)
                        + ", link clicked: " + incident.getAnswer(2)
                        + ", app installed: " + incident.getAnswer(3)
                        + ". Urgency level " + level
                        + ". Give the user 3 short, specific next steps. Do not invent "
                        + "phone numbers or URLs; refer to official bank channels and NSRC 997 only.";
                String aiText = aiHelper.askAndLog(prompt, "EMERGENCY_MODE");
                guidance.append("\n\nAI companion advice:\n").append(aiText);
            } catch (Exception aiFailure) {
                guidance.append("\n\n(AI guidance is currently unavailable; the "
                        + "checklist above remains your action plan.)");
            }
        }
        return guidance.toString();
    }

    /**
     * Marks one checklist item DONE/PENDING and persists the
     * incident. The incident summary is regenerated so the history
     * always reflects the current checklist progress.
     *
     * @param incident    the incident being worked through
     * @param actionIndex the checklist item index (0-based)
     * @param status      "DONE" or "PENDING"
     * @return true if updated and saved; false if the index is out
     *         of range
     * @throws StorageException if persistence fails
     */
    public boolean updateChecklist(Incident incident, int actionIndex, String status)
            throws StorageException {
        if (!incident.updateAction(actionIndex, status)) {
            return false;
        }
        incident.setIncidentSummary(buildSummary(incident));
        fileManager.saveIncidents();
        return true;
    }

    /**
     * Deletes an incident from history by id (shift deletion) and
     * persists the change.
     *
     * @param incidentId the incident to delete
     * @return true if found and deleted
     * @throws StorageException if persistence fails
     */
    public boolean deleteIncident(String incidentId) throws StorageException {
        if (!fileManager.deleteIncident(incidentId)) {
            return false;
        }
        fileManager.saveIncidents();
        return true;
    }

    /**
     * Retrieves the stored incident history.
     *
     * @return all incidents (never null; may be empty)
     */
    public Incident[] getIncidentHistory() {
        int count = fileManager.getIncidentCount();
        Incident[] history = new Incident[count];
        for (int i = 0; i < count; i++) {
            history[i] = fileManager.getIncident(i);
        }
        return history;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Next incident id in the sequence I001, I002, ... from the
     * highest stored suffix.
     */
    private String nextIncidentId() {
        int highest = 0;
        int count = fileManager.getIncidentCount();
        for (int i = 0; i < count; i++) {
            Incident in = fileManager.getIncident(i);
            String id = in.getIncidentId();
            if (id != null && id.length() >= 2 && id.charAt(0) == 'I') {
                try {
                    int number = Integer.parseInt(id.substring(1));
                    if (number > highest) {
                        highest = number;
                    }
                } catch (NumberFormatException e) {
                    // Non-numeric suffix: ignore
                }
            }
        }
        return String.format("I%03d", highest + 1);
    }

    private boolean isYes(String answer) {
        return answer != null && "YES".equalsIgnoreCase(answer.trim());
    }

    private String normaliseAnswer(String answer) {
        if (isYes(answer)) {
            return "YES";
        }
        return "NO";
    }

    private int urgencyIndex(String level) {
        for (int i = 0; i < URGENCY_LEVELS.length; i++) {
            if (URGENCY_LEVELS[i].equalsIgnoreCase(level)) {
                return i;
            }
        }
        return 2; // unknown level behaves as CAUTION
    }

    private String buildSummary(Incident incident) {
        int done = 0;
        for (int i = 0; i < Incident.CHECKLIST_SIZE; i++) {
            if ("DONE".equals(incident.getActionTaken(i))) {
                done++;
            }
        }
        return incident.getUrgencyLevel() + " incident - " + done + "/"
                + Incident.CHECKLIST_SIZE + " checklist actions done";
    }

    private String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
