package scamshield.storage;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

import scamshield.model.StorageException;

/**
 * Reads the application configuration from config.txt using
 * BufferedReader (the second text-reading technique taught in the
 * coursework).
 *
 * File format: one key=value pair per line, UTF-8, # starts a
 * comment. Expected keys:
 *
 *   api.endpoint=https://...
 *   api.key=...
 *   api.model=ilmu-glm-5.3
 *   server.port=8080
 *   admin.username=admin
 *   admin.passwordHash=...
 *   admin.salt=...
 *
 * config.txt holds real secrets and must never be committed;
 * config.example.txt documents the format without them.
 */
public class ConfigManager {

    private String apiEndpoint = "";
    private String apiKey = "";
    private String modelName = "ilmu-glm-5.3";
    private int serverPort = 8080;
    private String adminUsername = "admin";
    private String adminPasswordHash = "";
    private String adminSalt = "";

    private final String configFileName;

    /**
     * @param configFileName path to the configuration file, e.g. "config.txt"
     */
    public ConfigManager(String configFileName) {
        this.configFileName = configFileName;
    }

    /**
     * Loads the configuration file. A missing file keeps the defaults
     * (the AI layer will then fail gracefully into rule-based
     * fallback); an unreadable existing file is a hard error.
     *
     * @throws StorageException if the file exists but cannot be read.
     */
    public void loadConfiguration() throws StorageException {
        File file = new File(configFileName);
        if (!file.exists()) {
            System.out.println("Warning: " + configFileName
                    + " not found; using defaults and rule-based fallback.");
            return;
        }
        BufferedReader inputStream = null;
        try {
            inputStream = new BufferedReader(new FileReader(file));
            String line = inputStream.readLine();
            while (line != null) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    applyLine(line);
                }
                line = inputStream.readLine();
            }
        } catch (IOException e) {
            throw new StorageException("Could not read " + configFileName, e);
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

    /**
     * Applies one key=value line to this configuration.
     */
    private void applyLine(String line) {
        int equals = line.indexOf('=');
        if (equals <= 0) {
            return;
        }
        String key = line.substring(0, equals).trim();
        String value = line.substring(equals + 1).trim();
        if (key.equals("api.endpoint")) {
            apiEndpoint = value;
        } else if (key.equals("api.key")) {
            apiKey = value;
        } else if (key.equals("api.model")) {
            modelName = value;
        } else if (key.equals("server.port")) {
            try {
                serverPort = Integer.parseInt(value);
            } catch (NumberFormatException e) {
                System.out.println("Warning: invalid server.port value: " + value);
            }
        } else if (key.equals("admin.username")) {
            adminUsername = value;
        } else if (key.equals("admin.passwordHash")) {
            adminPasswordHash = value;
        } else if (key.equals("admin.salt")) {
            adminSalt = value;
        }
    }

    public String getApiEndpoint() {
        return apiEndpoint;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getModelName() {
        return modelName;
    }

    public int getServerPort() {
        return serverPort;
    }

    public String getAdminUsername() {
        return adminUsername;
    }

    public String getAdminPasswordHash() {
        return adminPasswordHash;
    }

    public String getAdminSalt() {
        return adminSalt;
    }

    /**
     * Test-support setter: injects AI endpoint/key/model settings
     * without a config.txt file so the smoke test can exercise the
     * full HTTP path against a local test server. Real deployments
     * always load from config.txt.
     *
     * @param endpoint AI service URL
     * @param apiKey   API key
     * @param model    model name
     */
    public void setAIConfigForTesting(String endpoint, String apiKey, String model) {
        this.apiEndpoint = endpoint;
        this.apiKey = apiKey;
        this.modelName = model;
    }

    /**
     * Test-support setter: injects administrator credentials without
     * a config.txt file so the smoke test can exercise a successful
     * login. Real deployments always load from config.txt.
     *
     * @param username administrator username
     * @param hash     SHA-256 hex hash of salt + password
     * @param salt     the salt used in the hash
     */
    public void setAdminCredentialsForTesting(String username, String hash, String salt) {
        this.adminUsername = username;
        this.adminPasswordHash = hash;
        this.adminSalt = salt;
    }
}
