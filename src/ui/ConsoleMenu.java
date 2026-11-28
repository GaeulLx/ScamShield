package scamshield.ui;

import java.util.Scanner;

import scamshield.model.AuthenticationException;
import scamshield.model.Entity;
import scamshield.model.Incident;
import scamshield.model.InvalidInputException;
import scamshield.model.ReportNotFoundException;
import scamshield.model.RiskAssessment;
import scamshield.model.ScamReport;
import scamshield.model.StorageException;

import scamshield.service.AdminManager;
import scamshield.service.ConnectionMapper;
import scamshield.service.EmergencyManager;
import scamshield.service.ReportManager;
import scamshield.service.ScamDetector;
import scamshield.storage.FileManager;

/**
 * The Scanner-based console menu required by the coursework.
 *
 * The main loop is a do-while sentinel loop (exit on 0), each
 * submenu redisplays after every action, and all tabular output
 * uses printf formatting. Every service call handles its own
 * exceptions so the menu never crashes on user error.
 */
public class ConsoleMenu {

    private final Scanner keyboard;
    private final FileManager fileManager;
    private final ReportManager reportManager;
    private final ConnectionMapper connectionMapper;
    private final ScamDetector scamDetector;
    private final EmergencyManager emergencyManager;
    private final AdminManager adminManager;

    /** Session token while an administrator is logged in. */
    private String adminSessionToken = null;

    /**
     * @param keyboard         shared Scanner (System.in)
     * @param fileManager      shared data owner
     * @param reportManager    report submission
     * @param connectionMapper intelligence search
     * @param scamDetector     detection
     * @param emergencyManager emergency mode
     * @param adminManager     admin authentication and moderation
     */
    public ConsoleMenu(Scanner keyboard, FileManager fileManager,
                       ReportManager reportManager,
                       ConnectionMapper connectionMapper,
                       ScamDetector scamDetector,
                       EmergencyManager emergencyManager,
                       AdminManager adminManager) {
        this.keyboard = keyboard;
        this.fileManager = fileManager;
        this.reportManager = reportManager;
        this.connectionMapper = connectionMapper;
        this.scamDetector = scamDetector;
        this.emergencyManager = emergencyManager;
        this.adminManager = adminManager;
    }

    /**
     * Runs the main menu until the user exits. do-while because the
     * menu must display at least once (coursework sentinel-loop
     * pattern).
     */
    public void displayMainMenu() {
        int choice = -1;
        do {
            printHeader("ScamShield - Think before you trust");
            System.out.println("1. Scam Detection");
            System.out.println("2. Scam Connection Map (search intelligence)");
            System.out.println("3. Submit a Scam Report");
            System.out.println("4. AI Emergency Mode");
            System.out.println("5. Administrator" + (adminSessionToken != null
                    ? " (logged in)" : " (login required)"));
            System.out.println("0. Exit");
            System.out.print("Enter choice: ");
            choice = readInt();
            switch (choice) {
                case 1:
                    displayDetectionMenu();
                    break;
                case 2:
                    displayConnectionMapMenu();
                    break;
                case 3:
                    displayReportMenu();
                    break;
                case 4:
                    displayEmergencyMenu();
                    break;
                case 5:
                    displayAdminMenu();
                    break;
                case 0:
                    System.out.println("Goodbye. Stay safe!");
                    break;
                default:
                    System.out.println("Invalid choice, please try again.");
            }
        } while (choice != 0);
    }

    // ------------------------------------------------------------------
    // Scam Detection
    // ------------------------------------------------------------------

    private void displayDetectionMenu() {
        int choice = -1;
        do {
            printHeader("Scam Detection");
            System.out.println("1. Analyse a text message");
            System.out.println("2. Analyse a URL");
            System.out.println("3. Analyse a screenshot (OCR)");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");
            choice = readInt();
            if (choice == 1) {
                System.out.print("Paste the message text: ");
                String text = readLine();
                try {
                    printAssessment(scamDetector.analyseText(text));
                } catch (InvalidInputException e) {
                    System.out.println("Error: " + e.getMessage());
                }
            } else if (choice == 2) {
                System.out.print("Enter the URL: ");
                String url = readLine();
                try {
                    printAssessment(scamDetector.analyseUrl(url));
                } catch (InvalidInputException e) {
                    System.out.println("Error: " + e.getMessage());
                }
            } else if (choice == 3) {
                System.out.print("Enter the screenshot file path: ");
                String path = readLine();
                try {
                    printAssessment(scamDetector.analyseScreenshot(path));
                } catch (InvalidInputException e) {
                    System.out.println("Error: " + e.getMessage());
                }
            } else if (choice != 0) {
                System.out.println("Invalid choice, please try again.");
            }
        } while (choice != 0);
    }

    // ------------------------------------------------------------------
    // Connection Map
    // ------------------------------------------------------------------

    private void displayConnectionMapMenu() {
        int choice = -1;
        do {
            printHeader("Scam Connection Map");
            System.out.println("1. Search by keyword (partial)");
            System.out.println("2. Look up entity by id");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");
            choice = readInt();
            if (choice == 1) {
                System.out.print("Enter search keyword: ");
                String keyword = readLine();
                Entity[] results = connectionMapper.searchEntities(keyword, null);
                if (results.length == 0) {
                    System.out.println("No matching approved intelligence found.");
                } else {
                    System.out.printf("%-6s %-10s %-25s %-12s %-8s%n",
                            "ID", "Type", "Identifier", "Strength", "Reports");
                    for (int i = 0; i < results.length; i++) {
                        Entity e = results[i];
                        if (!"APPROVED".equalsIgnoreCase(e.getStatus())) {
                            continue; // public users only see approved intelligence
                        }
                        System.out.printf("%-6s %-10s %-25s %-12s %-8d%n",
                                e.getEntityId(), e.getEntityType(),
                                e.getDisplayIdentifier(),
                                connectionMapper.calculateEvidenceStrength(e.getEntityId()),
                                connectionMapper.calculateReportCount(e.getEntityId()));
                        printConnections(e.getEntityId());
                    }
                }
            } else if (choice == 2) {
                System.out.print("Enter entity id (e.g. E001): ");
                String id = readLine().trim();
                String description = connectionMapper.getPublicDescription(id);
                if (description == null) {
                    System.out.println("No approved intelligence for " + id + ".");
                } else {
                    System.out.println(description);
                    printConnections(id);
                }
            } else if (choice != 0) {
                System.out.println("Invalid choice, please try again.");
            }
        } while (choice != 0);
    }

    private void printConnections(String entityId) {
        scamshield.model.Connection[] connections =
                connectionMapper.getConnections(entityId);
        for (int i = 0; i < connections.length; i++) {
            System.out.println("  -> " + connections[i]);
        }
    }

    // ------------------------------------------------------------------
    // Report submission
    // ------------------------------------------------------------------

    private void displayReportMenu() {
        printHeader("Submit a Scam Report");
        try {
            System.out.print("Describe what happened (min 10 characters): ");
            String description = readLine();
            System.out.print("Describe any evidence (optional): ");
            String evidence = readLine();

            System.out.println("How many entities to report? (1-5)");
            int entityTotal = readInt();
            ScamReport report = new ScamReport(null, description, evidence, null);
            for (int i = 0; i < entityTotal && i < ScamReport.MAX_ENTITIES; i++) {
                System.out.print("Entity type (PHONE/BANK/WEBSITE): ");
                String type = readLine().trim();
                System.out.print("Entity identifier: ");
                String identifier = readLine().trim();
                try {
                    String entityId = reportManager.registerEntity(type, identifier);
                    report.addEntity(entityId);
                    System.out.println("Registered as " + entityId);
                } catch (InvalidInputException e) {
                    System.out.println("Skipped: " + e.getMessage());
                }
            }
            if (report.getEntityCount() == 0) {
                System.out.println("A report needs at least one valid entity.");
                return;
            }
            String reportId = reportManager.submitReport(report);
            System.out.println("Report submitted: " + reportId + " (status PENDING)");
            if ("POSSIBLE".equals(report.getDuplicateFlag())) {
                System.out.println("Note: this looks like an existing report; "
                        + "it was flagged for administrator review.");
            }
        } catch (InvalidInputException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (StorageException e) {
            System.out.println("Storage error: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Emergency Mode
    // ------------------------------------------------------------------

    private void displayEmergencyMenu() {
        printHeader("AI Emergency Mode");
        System.out.println("ScamShield will ask a few questions. Answer YES or NO.");
        String[] answers = new String[EmergencyManager.TRIAGE_QUESTIONS.length];
        for (int i = 0; i < EmergencyManager.TRIAGE_QUESTIONS.length; i++) {
            System.out.print(EmergencyManager.TRIAGE_QUESTIONS[i] + " ");
            answers[i] = readLine().trim();
        }
        try {
            Incident incident = emergencyManager.startIncident(answers);
            System.out.println();
            System.out.println(emergencyManager.generateEmergencyGuidance(incident));
            System.out.println();

            // Let the user tick checklist items interactively.
            System.out.println("Tick actions as you complete them. 0 to stop.");
            while (true) {
                System.out.print("Action number done (1-8, 0 to stop): ");
                int action = readInt();
                if (action == 0) {
                    break;
                }
                if (action >= 1 && action <= Incident.CHECKLIST_SIZE) {
                    emergencyManager.updateChecklist(incident, action - 1, "DONE");
                    System.out.println("Action " + action + " marked DONE.");
                } else {
                    System.out.println("Enter a number from 1 to 8.");
                }
            }
        } catch (StorageException e) {
            System.out.println("Storage error: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Administrator
    // ------------------------------------------------------------------

    private void displayAdminMenu() {
        if (adminSessionToken == null) {
            adminLogin();
            if (adminSessionToken == null) {
                return; // login failed or cancelled: back to main
            }
        }
        int choice = -1;
        do {
            printHeader("Administrator Dashboard");
            System.out.println("1. View pending reports");
            System.out.println("2. Approve a report (with connections)");
            System.out.println("3. Reject a report");
            System.out.println("4. Moderation statistics");
            System.out.println("5. Logout");
            System.out.println("0. Back");
            System.out.print("Enter choice: ");
            choice = readInt();
            switch (choice) {
                case 1:
                    listPendingReports();
                    break;
                case 2:
                    approveReportFlow();
                    break;
                case 3:
                    rejectReportFlow();
                    break;
                case 4:
                    showStatistics();
                    break;
                case 5:
                    adminManager.logout(adminSessionToken);
                    adminSessionToken = null;
                    System.out.println("Logged out.");
                    return;
                case 0:
                    return;
                default:
                    System.out.println("Invalid choice, please try again.");
            }
        } while (choice != 0);
    }

    private void adminLogin() {
        printHeader("Administrator Login");
        System.out.print("Username: ");
        String username = readLine().trim();
        System.out.print("Password: ");
        String password = readLine();
        try {
            adminSessionToken = adminManager.authenticate(username, password);
            System.out.println("Login successful.");
        } catch (AuthenticationException e) {
            System.out.println("Login failed: " + e.getMessage());
        }
    }

    private void listPendingReports() {
        ScamReport[] pending = reportManager.getPendingReports();
        if (pending.length == 0) {
            System.out.println("No pending reports.");
            return;
        }
        System.out.printf("%-6s %-21s %-9s %-40s %-11s%n",
                "ID", "Submitted", "Status", "Description", "Duplicate?");
        for (int i = 0; i < pending.length; i++) {
            ScamReport r = pending[i];
            System.out.printf("%-6s %-21s %-9s %-40s %-11s%n",
                    r.getReportId(),
                    r.getSubmissionDate() == null ? "-" : r.getSubmissionDate().substring(0,
                            Math.min(19, r.getSubmissionDate().length())),
                    r.getStatus(),
                    truncate(r.getDescription(), 40),
                    r.getDuplicateFlag());
        }
    }

    private void approveReportFlow() {
        System.out.print("Report id to approve: ");
        String reportId = readLine().trim();
        try {
            // Show the report so the administrator can decide which
            // relationships the evidence actually supports.
            ScamReport report = reportManager.findReport(reportId);
            System.out.println("Entities in " + reportId + ": "
                    + report.entityIdsAsString());
            System.out.println("How many connections does the evidence support? ");
            int pairs = readInt();
            String[][] entityPairs = new String[pairs][2];
            for (int i = 0; i < pairs; i++) {
                System.out.print("Pair " + (i + 1) + " first entity id: ");
                entityPairs[i][0] = readLine().trim();
                System.out.print("Pair " + (i + 1) + " second entity id: ");
                entityPairs[i][1] = readLine().trim();
            }
            adminManager.approveReport(adminSessionToken, reportId, entityPairs);
            System.out.println("Report " + reportId + " approved; "
                    + pairs + " connection(s) created.");
        } catch (ReportNotFoundException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (AuthenticationException e) {
            System.out.println("Session expired: " + e.getMessage());
            adminSessionToken = null;
        } catch (IllegalArgumentException e) {
            System.out.println("Rejected: " + e.getMessage());
        } catch (StorageException e) {
            System.out.println("Storage error: " + e.getMessage());
        }
    }

    private void rejectReportFlow() {
        System.out.print("Report id to reject: ");
        String reportId = readLine().trim();
        try {
            adminManager.rejectReport(adminSessionToken, reportId);
            System.out.println("Report " + reportId + " rejected; "
                    + "its connections were removed from public intelligence.");
        } catch (ReportNotFoundException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (AuthenticationException e) {
            System.out.println("Session expired: " + e.getMessage());
            adminSessionToken = null;
        } catch (StorageException e) {
            System.out.println("Storage error: " + e.getMessage());
        }
    }

    private void showStatistics() {
        try {
            int[][] stats = adminManager.getModerationStatistics(adminSessionToken);
            System.out.println("Entity counts (type x status):");
            System.out.printf("%-10s %-9s %-9s %-9s%n",
                    "Type", "PENDING", "APPROVED", "REJECTED");
            String[] types = { "PHONE", "BANK", "WEBSITE" };
            for (int row = 0; row < stats.length; row++) {
                System.out.printf("%-10s %-9d %-9d %-9d%n",
                        types[row], stats[row][0], stats[row][1], stats[row][2]);
            }
        } catch (AuthenticationException e) {
            System.out.println("Session expired: " + e.getMessage());
            adminSessionToken = null;
        }
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    private void printAssessment(RiskAssessment assessment) {
        System.out.println();
        System.out.printf("Risk level: %s (%d/100)%n",
                assessment.getRiskLevel(), assessment.getRiskScore());
        System.out.println(assessment.getExplanation());
        String[] indicators = assessment.getSuspiciousIndicators();
        if (indicators != null && indicators.length > 0) {
            System.out.println("Warning signs:");
            for (int i = 0; i < indicators.length; i++) {
                System.out.println("  - " + indicators[i]);
            }
        }
        System.out.println("Recommended: " + assessment.getRecommendedActions());
    }

    private void printHeader(String title) {
        System.out.println();
        System.out.println("========================================");
        System.out.println(title);
        System.out.println("========================================");
    }

    /**
     * Reads an integer, treating invalid input as -1 so the menu
     * re-displays instead of crashing. When input is exhausted
     * (Ctrl+Z/Ctrl+D or end of script) the caller is signalled to
     * exit rather than crashing the Scanner.
     */
    private int readInt() {
        if (!keyboard.hasNextLine()) {
            System.out.println();
            System.out.println("Input closed; exiting ScamShield.");
            return 0; // main loop choice 0 = clean exit
        }
        String line = readLine().trim();
        try {
            return Integer.parseInt(line);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Reads a line, returning the empty string when input is
     * exhausted (Ctrl+Z/Ctrl+D) so callers fail validation instead
     * of crashing.
     */
    private String readLine() {
        if (!keyboard.hasNextLine()) {
            return "";
        }
        return keyboard.nextLine();
    }

    private String truncate(String text, int width) {
        if (text == null) {
            return "-";
        }
        if (text.length() <= width) {
            return text;
        }
        return text.substring(0, width - 3) + "...";
    }
}
