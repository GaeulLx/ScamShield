import java.util.Scanner;

import scamshield.ai.AIHelper;
import scamshield.api.ApiServer;
import scamshield.service.AdminManager;
import scamshield.service.ConnectionMapper;
import scamshield.service.EmergencyManager;
import scamshield.service.ReportManager;
import scamshield.service.ScamDetector;
import scamshield.storage.ConfigManager;
import scamshield.storage.FileManager;
import scamshield.ui.ConsoleMenu;

/**
 * ScamShield application entry point.
 *
 * One launch of Main starts the entire system: configuration and
 * data are loaded once, the shared FileManager is handed to every
 * service, the local HTTP server serves the API and frontend, and
 * the Scanner console menu (the coursework-required text interface)
 * runs in the foreground. Exiting the console menu stops the server.
 */
public class Main {

    private static final String DATA_DIRECTORY = "data";
    private static final String CONFIG_FILE = "config.txt";
    private static final String FRONTEND_DIRECTORY = "frontend";

    public static void main(String[] args) {
        System.out.println("ScamShield starting...");
        System.out.println("Think before you trust. DETECT. INVESTIGATE. RESPOND.");
        System.out.println();

        try {
            startApplication();
        } catch (Exception e) {
            System.out.println("ScamShield could not start: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Wires the storage, service, API and UI layers together and
     * runs the application: the HTTP server starts in the
     * background, then the console menu runs in the foreground until
     * the user exits, at which point the server stops. Exiting the
     * console menu shuts the whole application down.
     */
    private static void startApplication() throws Exception {
        FileManager fileManager = new FileManager(DATA_DIRECTORY);
        fileManager.loadAllData();
        fileManager.loadAssessmentsFromBinaryCache();

        ConfigManager configManager = new ConfigManager(CONFIG_FILE);
        configManager.loadConfiguration();

        AIHelper aiHelper = new AIHelper(configManager, fileManager);
        ReportManager reportManager = new ReportManager(fileManager);
        ConnectionMapper connectionMapper = new ConnectionMapper(fileManager);
        ScamDetector scamDetector = new ScamDetector(aiHelper, fileManager);
        EmergencyManager emergencyManager = new EmergencyManager(aiHelper, fileManager);
        AdminManager adminManager = new AdminManager(configManager, fileManager,
                reportManager);

        System.out.println("Loaded " + fileManager.getEntityCount() + " entities, "
                + fileManager.getReportCount() + " reports, "
                + fileManager.getConnectionCount() + " connections, "
                + fileManager.getIncidentCount() + " incidents.");
        if (configManager.getApiKey().isEmpty()
                || configManager.getApiKey().startsWith("YOUR_")) {
            System.out.println("AI service not configured; rule-based fallback active.");
        }
        System.out.println();

        ApiServer apiServer = new ApiServer(fileManager, reportManager,
                connectionMapper, scamDetector, emergencyManager, adminManager,
                FRONTEND_DIRECTORY, configManager.getServerPort());
        apiServer.startServer();
        System.out.println("Open http://127.0.0.1:" + apiServer.getPort()
                + "/ in your browser, or use the console menu below.");
        System.out.println("Exiting the console menu (choice 0) stops the server.");
        System.out.println();

        Scanner keyboard = new Scanner(System.in);
        ConsoleMenu menu = new ConsoleMenu(keyboard, fileManager, reportManager,
                connectionMapper, scamDetector, emergencyManager, adminManager);
        menu.displayMainMenu();
        keyboard.close();
        apiServer.stopServer();
    }
}
