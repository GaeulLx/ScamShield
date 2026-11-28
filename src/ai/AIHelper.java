package scamshield.ai;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import scamshield.model.AIServiceException;
import scamshield.storage.ConfigManager;
import scamshield.storage.FileManager;

/**
 * The single gateway for every AI request in ScamShield.
 *
 * Responsibilities:
 * - Read the endpoint, API key and model from ConfigManager.
 * - Build the request JSON manually (JsonHelper, String methods only).
 * - Send it with HttpURLConnection.
 * - Read the response and return the text.
 * - Log every response that will be shown to a user in ai_log.txt.
 * - Throw AIServiceException on any failure; callers fall back to
 *   rule-based behaviour and never crash.
 *
 * The endpoint and request schema are read from config.txt because
 * the exact ILMU Console API contract still has to be verified
 * before the hackathon; switching providers is a config change,
 * not a code change.
 */
public class AIHelper {

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 20000;

    private final ConfigManager configManager;
    private final FileManager fileManager;

    /**
     * @param configManager source of API settings
     * @param fileManager   owner of ai_log.txt
     */
    public AIHelper(ConfigManager configManager, FileManager fileManager) {
        this.configManager = configManager;
        this.fileManager = fileManager;
    }

    /**
     * Sends one prompt to the configured AI service and returns the
     * response text.
     *
     * Precondition: configuration has been loaded.
     *
     * @param prompt the user-facing prompt text
     * @return the AI response text
     * @throws AIServiceException on any request, response or parsing
     *                             failure
     */
    public String ask(String prompt) throws AIServiceException {
        if (prompt == null || prompt.trim().isEmpty()) {
            throw new AIServiceException("The AI prompt is empty.");
        }
        String endpoint = configManager.getApiEndpoint();
        String apiKey = configManager.getApiKey();
        if (endpoint.isEmpty() || apiKey.isEmpty()
                || apiKey.startsWith("YOUR_")) {
            throw new AIServiceException(
                    "AI service is not configured (api.endpoint / api.key missing in config.txt).");
        }
        String requestJson = buildRequestJson(prompt);
        String responseJson = sendRequest(endpoint, apiKey, requestJson);
        return extractResponseText(responseJson);
    }

    /**
     * Asks the AI and, if the response succeeds, logs it as a
     * response shown to a user. Use this variant everywhere a user
     * will see the text; use ask() for internal AI calls.
     *
     * @param prompt  the prompt
     * @param feature feature label for the log, e.g. "SCAM_DETECTION"
     * @return the AI response text
     * @throws AIServiceException on request failure
     */
    public String askAndLog(String prompt, String feature) throws AIServiceException {
        String response = ask(prompt);
        try {
            fileManager.logAIResponse(now(), feature, response);
        } catch (scamshield.model.StorageException e) {
            // A logging failure must never break the user-facing
            // response; report it and continue.
            System.out.println("Warning: could not log AI response: " + e.getMessage());
        }
        return response;
    }

    /**
     * Builds the chat request JSON: a single-message conversation
     * for the configured model.
     */
    private String buildRequestJson(String prompt) {
        String model = configManager.getModelName();
        return JsonHelper.jsonObject(
                "model", model,
                "messages", JsonHelper.fragment(JsonHelper.jsonArrayRaw(new String[] {
                        JsonHelper.jsonObject("role", "user", "content", prompt)
                })));
    }

    /**
     * Posts the request body and returns the raw response text.
     */
    private String sendRequest(String endpoint, String apiKey, String body)
            throws AIServiceException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(endpoint);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);

            OutputStream out = connection.getOutputStream();
            out.write(body.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.close();

            int status = connection.getResponseCode();
            if (status != 200) {
                String errorBody = readStream(connection.getErrorStream());
                throw new AIServiceException(
                        "AI service returned HTTP " + status
                        + (errorBody.isEmpty() ? "" : ": " + errorBody));
            }
            return readStream(connection.getInputStream());
        } catch (IOException e) {
            throw new AIServiceException(
                    "Could not reach the AI service at " + endpoint, e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Reads a full stream into one string (BufferedReader line loop).
     */
    private String readStream(java.io.InputStream stream) {
        if (stream == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            String line = reader.readLine();
            while (line != null) {
                if (text.length() > 0) {
                    text.append('\n');
                }
                text.append(line);
                line = reader.readLine();
            }
        } catch (IOException e) {
            // Fall through: return what was read so far.
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException e) {
                    // Closing a finished read is best-effort only.
                }
            }
        }
        return text.toString();
    }

    /**
     * Extracts the assistant reply from a chat-style response. Tries
     * the common layouts in order (choices[0].message.content, then
     * a flat content/output field); a malformed response throws so
     * the caller can use its fallback.
     */
    private String extractResponseText(String responseJson) throws AIServiceException {
        if (responseJson == null || responseJson.trim().isEmpty()) {
            throw new AIServiceException("The AI service returned an empty response.");
        }
        // Layout 1: { "choices": [ { "message": { "content": "..." } } ] }
        String choices = getStringArrayFirstObject(responseJson, "choices");
        if (choices != null) {
            String message = JsonHelper.getObject(choices, "message");
            if (message != null) {
                String content = JsonHelper.getString(message, "content");
                if (content != null && !content.isEmpty()) {
                    return content;
                }
            }
        }
        // Layout 2: flat { "content": "..." } or { "output": "..." }
        String content = JsonHelper.getString(responseJson, "content");
        if (content != null && !content.isEmpty()) {
            return content;
        }
        String output = JsonHelper.getString(responseJson, "output");
        if (output != null && !output.isEmpty()) {
            return output;
        }
        throw new AIServiceException(
                "Could not read the AI response (unrecognised format).");
    }

    /**
     * Extracts the first element of a JSON array field that holds
     * objects, using brace matching to find its end.
     */
    private String getStringArrayFirstObject(String json, String key) {
        int valueStart = JsonHelper.findArrayValueStart(json, key);
        if (valueStart < 0 || valueStart >= json.length()
                || json.charAt(valueStart) != '{') {
            return null;
        }
        int depth = 0;
        boolean inQuotes = false;
        for (int i = valueStart; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inQuotes) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return json.substring(valueStart, i + 1);
                }
            }
        }
        return null;
    }

    /**
     * @return the current time as an ISO-formatted timestamp.
     */
    private String now() {
        return java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
