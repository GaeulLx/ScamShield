package scamshield.api;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import scamshield.ai.JsonHelper;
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
 * Processes every incoming HTTP request: validates the method and
 * path, calls the service layer, and returns JSON responses with
 * the agreed status-code conventions (200 OK, 201 created, 400
 * invalid input, 401 authentication required, 404 not found,
 * 500 internal error, 503 service unavailable).
 *
 * Administrator endpoints validate the session cookie server-side;
 * hidden frontend navigation alone never grants access.
 */
public class RequestHandler implements HttpHandler {

    private final FileManager fileManager;
    private final ReportManager reportManager;
    private final ConnectionMapper connectionMapper;
    private final ScamDetector scamDetector;
    private final EmergencyManager emergencyManager;
    private final AdminManager adminManager;

    /**
     * @param fileManager      shared data owner
     * @param reportManager    report submission
     * @param connectionMapper intelligence search
     * @param scamDetector     detection
     * @param emergencyManager emergency mode
     * @param adminManager     admin authentication and moderation
     */
    public RequestHandler(FileManager fileManager, ReportManager reportManager,
                          ConnectionMapper connectionMapper, ScamDetector scamDetector,
                          EmergencyManager emergencyManager, AdminManager adminManager) {
        this.fileManager = fileManager;
        this.reportManager = reportManager;
        this.connectionMapper = connectionMapper;
        this.scamDetector = scamDetector;
        this.emergencyManager = emergencyManager;
        this.adminManager = adminManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            if ("GET".equals(method)) {
                handleGet(exchange, path);
            } else if ("POST".equals(method)) {
                handlePost(exchange, path);
            } else if ("DELETE".equals(method)) {
                handleDelete(exchange, path);
            } else {
                sendJson(exchange, 405, errorJson("Method not allowed."));
            }
        } catch (InvalidInputException e) {
            sendJson(exchange, 400, errorJson(e.getMessage()));
        } catch (AuthenticationException e) {
            sendJson(exchange, 401, errorJson(e.getMessage()));
        } catch (ReportNotFoundException e) {
            sendJson(exchange, 404, errorJson(e.getMessage()));
        } catch (StorageException e) {
            sendJson(exchange, 500, errorJson("Storage failure: " + e.getMessage()));
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, errorJson(e.getMessage()));
        } catch (Exception e) {
            sendJson(exchange, 500, errorJson("Internal error: " + e.getMessage()));
        } finally {
            exchange.close();
        }
    }

    // ------------------------------------------------------------------
    // GET routes
    // ------------------------------------------------------------------

    private void handleGet(HttpExchange exchange, String path) throws Exception {
        if (path.equals("/api/dashboard")) {
            handleDashboard(exchange);
        } else if (path.equals("/api/entities")) {
            handleEntitySearch(exchange);
        } else if (path.startsWith("/api/entities/")) {
            handleEntityDetails(exchange, path.substring("/api/entities/".length()));
        } else if (path.equals("/api/emergency/history")) {
            handleIncidentHistory(exchange);
        } else if (path.equals("/api/admin/reports")) {
            requireSession(exchange);
            handlePendingReports(exchange);
        } else if (path.equals("/api/admin/statistics")) {
            requireSession(exchange);
            handleAdminStatistics(exchange);
        } else {
            sendJson(exchange, 404, errorJson("Unknown endpoint: " + path));
        }
    }

    /**
     * GET /api/dashboard — public statistics for the landing page.
     * Pending and rejected reports are excluded from public counts.
     */
    private void handleDashboard(HttpExchange exchange) throws IOException {
        int approvedEntities = 0;
        int pendingReports = 0;
        int approvedReports = 0;
        for (int i = 0; i < fileManager.getEntityCount(); i++) {
            if ("APPROVED".equalsIgnoreCase(fileManager.getEntity(i).getStatus())) {
                approvedEntities++;
            }
        }
        for (int i = 0; i < fileManager.getReportCount(); i++) {
            String status = fileManager.getReport(i).getStatus();
            if ("PENDING".equalsIgnoreCase(status)) {
                pendingReports++;
            } else if ("APPROVED".equalsIgnoreCase(status)) {
                approvedReports++;
            }
        }
        String json = JsonHelper.jsonObject(
                "success", true,
                "approvedEntities", approvedEntities,
                "approvedReports", approvedReports,
                "pendingReports", pendingReports,
                "connections", fileManager.getConnectionCount(),
                "incidents", fileManager.getIncidentCount());
        sendJson(exchange, 200, json);
    }

    /**
     * GET /api/entities?keyword=...&type=... — public intelligence
     * search; only APPROVED entities are returned, with masked
     * identifiers.
     */
    private void handleEntitySearch(HttpExchange exchange) throws IOException {
        QueryParams query = parseQuery(exchange);
        String keyword = query.containsKey("keyword") ? query.get("keyword") : "";
        String type = query.containsKey("type") ? query.get("type") : null;
        Entity[] matches = connectionMapper.searchEntities(keyword, type);

        StringBuilder array = new StringBuilder("[");
        int emitted = 0;
        for (int i = 0; i < matches.length; i++) {
            Entity e = matches[i];
            if (!"APPROVED".equalsIgnoreCase(e.getStatus())) {
                continue; // public API serves approved intelligence only
            }
            if (emitted > 0) {
                array.append(",");
            }
            array.append(JsonHelper.jsonObject(
                    "entityId", e.getEntityId(),
                    "type", e.getEntityType(),
                    "display", e.getDisplayIdentifier(),
                    "evidence", connectionMapper.calculateEvidenceStrength(e.getEntityId()),
                    "reports", connectionMapper.calculateReportCount(e.getEntityId())));
            emitted++;
        }
        array.append("]");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "entities", JsonHelper.fragment(array.toString())));
    }

    /**
     * GET /api/entities/{id} — public details for one entity with
     * its approved connections.
     */
    private void handleEntityDetails(HttpExchange exchange, String entityId)
            throws IOException {
        String description = connectionMapper.getPublicDescription(entityId);
        if (description == null) {
            sendJson(exchange, 404, errorJson(
                    "No approved intelligence for " + entityId + "."));
            return;
        }
        scamshield.model.Connection[] connections =
                connectionMapper.getConnections(entityId);
        StringBuilder array = new StringBuilder("[");
        for (int i = 0; i < connections.length; i++) {
            if (i > 0) {
                array.append(",");
            }
            array.append(JsonHelper.jsonObject(
                    "connectionId", connections[i].getConnectionId(),
                    "otherEntity", connections[i].getOtherEntity(entityId),
                    "reportId", connections[i].getReportId()));
        }
        array.append("]");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "entityId", entityId,
                "description", description,
                "connections", JsonHelper.fragment(array.toString())));
    }

    /**
     * GET /api/emergency/history — the local incident history.
     */
    private void handleIncidentHistory(HttpExchange exchange) throws IOException {
        Incident[] history = emergencyManager.getIncidentHistory();
        StringBuilder array = new StringBuilder("[");
        for (int i = 0; i < history.length; i++) {
            if (i > 0) {
                array.append(",");
            }
            array.append(JsonHelper.jsonObject(
                    "incidentId", history[i].getIncidentId(),
                    "date", history[i].getIncidentDate(),
                    "urgency", history[i].getUrgencyLevel(),
                    "summary", history[i].getIncidentSummary()));
        }
        array.append("]");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "incidents", JsonHelper.fragment(array.toString())));
    }

    /**
     * GET /api/admin/reports — the moderation queue.
     */
    private void handlePendingReports(HttpExchange exchange) throws IOException {
        ScamReport[] pending = reportManager.getPendingReports();
        StringBuilder array = new StringBuilder("[");
        for (int i = 0; i < pending.length; i++) {
            if (i > 0) {
                array.append(",");
            }
            array.append(JsonHelper.jsonObject(
                    "reportId", pending[i].getReportId(),
                    "submitted", pending[i].getSubmissionDate(),
                    "status", pending[i].getStatus(),
                    "description", pending[i].getDescription(),
                    "evidence", pending[i].getEvidenceDescription(),
                    "entities", pending[i].entityIdsAsString(),
                    "duplicate", pending[i].getDuplicateFlag()));
        }
        array.append("]");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "reports", JsonHelper.fragment(array.toString())));
    }

    /**
     * GET /api/admin/statistics — moderation statistics matrix.
     */
    private void handleAdminStatistics(HttpExchange exchange)
            throws IOException, AuthenticationException {
        int[][] stats = adminManager.getModerationStatistics(sessionToken(exchange));
        StringBuilder array = new StringBuilder("[");
        for (int row = 0; row < stats.length; row++) {
            if (row > 0) {
                array.append(",");
            }
            StringBuilder rowJson = new StringBuilder("[");
            for (int col = 0; col < stats[row].length; col++) {
                if (col > 0) {
                    rowJson.append(",");
                }
                rowJson.append(stats[row][col]);
            }
            rowJson.append("]");
            array.append(rowJson);
        }
        array.append("]");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "types", JsonHelper.fragment(JsonHelper.jsonArray(
                        new String[] { "PHONE", "BANK", "WEBSITE" })),
                "statuses", JsonHelper.fragment(JsonHelper.jsonArray(
                        new String[] { "PENDING", "APPROVED", "REJECTED" })),
                "matrix", JsonHelper.fragment(array.toString())));
    }

    // ------------------------------------------------------------------
    // POST routes
    // ------------------------------------------------------------------

    private void handlePost(HttpExchange exchange, String path) throws Exception {
        if (path.equals("/api/detect")) {
            handleDetect(exchange);
        } else if (path.equals("/api/reports")) {
            handleReportSubmission(exchange);
        } else if (path.equals("/api/emergency")) {
            handleEmergencyStart(exchange);
        } else if (path.equals("/api/emergency/update")) {
            handleEmergencyUpdate(exchange);
        } else if (path.equals("/api/admin/login")) {
            handleAdminLogin(exchange);
        } else if (path.equals("/api/admin/logout")) {
            handleAdminLogout(exchange);
        } else if (path.equals("/api/admin/review")) {
            requireSession(exchange);
            handleAdminReview(exchange);
        } else {
            sendJson(exchange, 404, errorJson("Unknown endpoint: " + path));
        }
    }

    /**
     * POST /api/detect — analyse TEXT, URL or SCREENSHOT content.
     */
    private void handleDetect(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        String type = JsonHelper.getString(body, "type");
        String content = JsonHelper.getString(body, "content");
        if (type == null || content == null) {
            throw new InvalidInputException("Both 'type' and 'content' are required.");
        }
        RiskAssessment assessment;
        if ("TEXT".equalsIgnoreCase(type)) {
            assessment = scamDetector.analyseText(content);
        } else if ("URL".equalsIgnoreCase(type)) {
            assessment = scamDetector.analyseUrl(content);
        } else if ("SCREENSHOT".equalsIgnoreCase(type)) {
            assessment = scamDetector.analyseScreenshot(content);
        } else {
            throw new InvalidInputException("Unknown detection type: " + type);
        }
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "riskLevel", assessment.getRiskLevel(),
                "riskScore", assessment.getRiskScore(),
                "explanation", assessment.getExplanation(),
                "indicators", JsonHelper.fragment(JsonHelper.jsonArray(
                        assessment.getSuspiciousIndicators() == null
                                ? new String[0] : assessment.getSuspiciousIndicators())),
                "recommendations", assessment.getRecommendedActions()));
    }

    /**
     * POST /api/reports — submit a scam report. Entities are given
     * inline as type/identifier pairs and registered on submission.
     */
    private void handleReportSubmission(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        String description = JsonHelper.getString(body, "description");
        String evidence = JsonHelper.getString(body, "evidenceDescription");
        if (description == null || description.trim().length() < 10) {
            throw new InvalidInputException(
                    "'description' of at least 10 characters is required.");
        }
        ScamReport report = new ScamReport(null, description,
                evidence == null ? "" : evidence, null);
        // Entities arrive as a JSON array of {"type","identifier"}.
        String entitySpec = JsonHelper.getStringArrayAsRaw(body, "entities");
        if (entitySpec == null || entitySpec.trim().isEmpty()) {
            throw new InvalidInputException("At least one entity is required.");
        }
        registerReportEntities(report, entitySpec);
        if (report.getEntityCount() == 0) {
            throw new InvalidInputException("At least one valid entity is required.");
        }
        String reportId = reportManager.submitReport(report);
        sendJson(exchange, 201, JsonHelper.jsonObject(
                "success", true,
                "reportId", reportId,
                "status", report.getStatus(),
                "duplicateFlag", report.getDuplicateFlag(),
                "message", "Your report has been submitted."));
    }

    /**
     * Registers each inline entity, skipping invalid ones (rejected
     * entities produce a warning, not a failed submission).
     */
    private void registerReportEntities(ScamReport report, String entitySpec)
            throws StorageException {
        String[] specs = JsonHelper.getStringArray(entitySpec, "entities");
        // getStringArray handles string arrays; object arrays need
        // per-object parsing, so walk the raw fragments.
        for (int i = 0; i < specs.length && report.getEntityCount() < ScamReport.MAX_ENTITIES; i++) {
            registerOneEntity(report, specs[i]);
        }
        // Also parse object form: [{"type":"PHONE","identifier":"..."}]
        if (report.getEntityCount() == 0) {
            registerObjectEntities(report, entitySpec);
        }
    }

    private void registerOneEntity(ScamReport report, String spec)
            throws StorageException {
        String type = JsonHelper.getString(spec, "type");
        String identifier = JsonHelper.getString(spec, "identifier");
        if (type == null || identifier == null) {
            return;
        }
        try {
            String entityId = reportManager.registerEntity(type, identifier);
            report.addEntity(entityId);
        } catch (InvalidInputException e) {
            System.out.println("Warning: skipped invalid entity in report: "
                    + e.getMessage());
        }
    }

    /**
     * Parses an array of entity objects without a JSON library:
     * repeatedly extracts the next {...} fragment and reads its
     * fields.
     */
    private void registerObjectEntities(ScamReport report, String raw)
            throws StorageException {
        int cursor = 0;
        while (report.getEntityCount() < ScamReport.MAX_ENTITIES) {
            int open = raw.indexOf('{', cursor);
            if (open < 0) {
                break;
            }
            int depth = 0;
            boolean inQuotes = false;
            int close = -1;
            for (int i = open; i < raw.length(); i++) {
                char c = raw.charAt(i);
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
                        close = i;
                        break;
                    }
                }
            }
            if (close < 0) {
                break;
            }
            registerOneEntity(report, raw.substring(open, close + 1));
            cursor = close + 1;
        }
    }

    /**
     * POST /api/emergency — start an incident from the four triage
     * answers.
     */
    private void handleEmergencyStart(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        String[] answers = JsonHelper.getStringArray(body, "answers");
        if (answers.length != Incident.QUESTION_COUNT) {
            throw new InvalidInputException("Exactly " + Incident.QUESTION_COUNT
                    + " answers (YES/NO) are required.");
        }
        Incident incident = emergencyManager.startIncident(answers);
        sendJson(exchange, 201, JsonHelper.jsonObject(
                "success", true,
                "incidentId", incident.getIncidentId(),
                "urgency", incident.getUrgencyLevel(),
                "guidance", emergencyManager.generateEmergencyGuidance(incident)));
    }

    /**
     * POST /api/emergency/update — tick a checklist item.
     */
    private void handleEmergencyUpdate(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        String incidentId = JsonHelper.getString(body, "incidentId");
        int actionIndex = JsonHelper.getInt(body, "action") - 1;
        String status = JsonHelper.getString(body, "status");
        Incident incident = findIncident(incidentId);
        if (incident == null) {
            throw new InvalidInputException("Unknown incident: " + incidentId);
        }
        if (status == null || status.isEmpty()) {
            status = "DONE";
        }
        if (!emergencyManager.updateChecklist(incident, actionIndex, status)) {
            throw new InvalidInputException(
                    "Action must be between 1 and " + Incident.CHECKLIST_SIZE + ".");
        }
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "incidentId", incidentId,
                "checklist", incident.actionsAsString()));
    }

    /**
     * POST /api/admin/login — validates credentials and sets the
     * session cookie.
     */
    private void handleAdminLogin(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        String username = JsonHelper.getString(body, "username");
        String password = JsonHelper.getString(body, "password");
        String token = adminManager.authenticate(username, password);
        exchange.getResponseHeaders().add("Set-Cookie",
                "scamshield_session=" + token + "; HttpOnly; Path=/");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "message", "Administrator session opened."));
    }

    /**
     * POST /api/admin/logout — invalidates the session.
     */
    private void handleAdminLogout(HttpExchange exchange) throws IOException {
        String token = sessionToken(exchange);
        if (token != null) {
            adminManager.logout(token);
        }
        exchange.getResponseHeaders().add("Set-Cookie",
                "scamshield_session=; HttpOnly; Path=/; Max-Age=0");
        sendJson(exchange, 200, JsonHelper.jsonObject(
                "success", true,
                "message", "Logged out."));
    }

    /**
     * POST /api/admin/review — approve or reject a report.
     * Approval requires the administrator's evidence-supported
     * entity pairs; unsupported pairs are rejected.
     */
    private void handleAdminReview(HttpExchange exchange) throws Exception {
        String body = readBody(exchange);
        String reportId = JsonHelper.getString(body, "reportId");
        String decision = JsonHelper.getString(body, "decision");
        if (reportId == null || decision == null) {
            throw new InvalidInputException("'reportId' and 'decision' are required.");
        }
        if ("APPROVE".equalsIgnoreCase(decision)) {
            String[][] pairs = parseEntityPairs(body);
            adminManager.approveReport(sessionToken(exchange), reportId, pairs);
            sendJson(exchange, 200, JsonHelper.jsonObject(
                    "success", true,
                    "reportId", reportId,
                    "message", "Report approved; connections created."));
        } else if ("REJECT".equalsIgnoreCase(decision)) {
            adminManager.rejectReport(sessionToken(exchange), reportId);
            sendJson(exchange, 200, JsonHelper.jsonObject(
                    "success", true,
                    "reportId", reportId,
                    "message", "Report rejected; connections removed."));
        } else {
            throw new InvalidInputException("decision must be APPROVE or REJECT.");
        }
    }

    /**
     * Parses the connections array of pair objects:
     * [{"entityId1":"E001","entityId2":"E002"}]
     * Uses a plain array with a counter (no Collections Framework),
     * growing by reallocation when needed.
     */
    private String[][] parseEntityPairs(String body) {
        String pairsRaw = JsonHelper.getStringArrayAsRaw(body, "connections");
        if (pairsRaw == null || pairsRaw.trim().isEmpty()) {
            return new String[0][];
        }
        String[][] pairs = new String[4][];
        int pairCount = 0;
        int cursor = 0;
        while (true) {
            int open = pairsRaw.indexOf('{', cursor);
            if (open < 0) {
                break;
            }
            int close = findObjectEnd(pairsRaw, open);
            if (close < 0) {
                break;
            }
            String pairJson = pairsRaw.substring(open, close + 1);
            String id1 = JsonHelper.getString(pairJson, "entityId1");
            String id2 = JsonHelper.getString(pairJson, "entityId2");
            if (id1 != null && id2 != null) {
                if (pairCount >= pairs.length) {
                    pairs = growPairs(pairs, pairCount);
                }
                pairs[pairCount] = new String[] { id1, id2 };
                pairCount++;
            }
            cursor = close + 1;
        }
        return trimPairs(pairs, pairCount);
    }

    /** Doubles the pair-array capacity by reallocation. */
    private String[][] growPairs(String[][] source, int count) {
        String[][] grown = new String[source.length * 2][];
        for (int i = 0; i < count; i++) {
            grown[i] = source[i];
        }
        return grown;
    }

    /** Returns a right-sized copy of the pair array. */
    private String[][] trimPairs(String[][] source, int count) {
        String[][] result = new String[count][];
        for (int i = 0; i < count; i++) {
            result[i] = source[i];
        }
        return result;
    }

    private int findObjectEnd(String text, int open) {
        int depth = 0;
        boolean inQuotes = false;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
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
                    return i;
                }
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------
    // DELETE routes
    // ------------------------------------------------------------------

    private void handleDelete(HttpExchange exchange, String path) throws Exception {
        if (path.startsWith("/api/emergency/")) {
            String incidentId = path.substring("/api/emergency/".length());
            if (!emergencyManager.deleteIncident(incidentId)) {
                sendJson(exchange, 404, errorJson("Unknown incident: " + incidentId));
                return;
            }
            sendJson(exchange, 200, JsonHelper.jsonObject(
                    "success", true,
                    "message", "Incident " + incidentId + " deleted."));
        } else {
            sendJson(exchange, 404, errorJson("Unknown endpoint: " + path));
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Extracts the session token from the Cookie header.
     */
    private String sessionToken(HttpExchange exchange) {
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookieHeader == null) {
            return null;
        }
        String[] cookies = cookieHeader.split(";");
        for (int i = 0; i < cookies.length; i++) {
            String cookie = cookies[i].trim();
            if (cookie.startsWith("scamshield_session=")) {
                return cookie.substring("scamshield_session=".length());
            }
        }
        return null;
    }

    /**
     * Validates the admin session for protected routes; throws 401
     * when absent or invalid.
     */
    private void requireSession(HttpExchange exchange) throws AuthenticationException {
        String token = sessionToken(exchange);
        if (token == null || !adminManager.validateSession(token)) {
            throw new AuthenticationException(
                    "Administrator authentication required.");
        }
    }

    private Incident findIncident(String incidentId) {
        Incident[] history = emergencyManager.getIncidentHistory();
        for (int i = 0; i < history.length; i++) {
            if (history[i].getIncidentId() != null
                    && history[i].getIncidentId().equals(incidentId)) {
                return history[i];
            }
        }
        return null;
    }

    /**
     * Reads the request body as UTF-8 text (BufferedReader loop).
     */
    private String readBody(HttpExchange exchange) throws IOException {
        StringBuilder body = new StringBuilder();
        java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(exchange.getRequestBody(),
                        StandardCharsets.UTF_8));
        int c = reader.read();
        while (c != -1) {
            body.append((char) c);
            c = reader.read();
        }
        return body.toString();
    }

    /**
     * Holds one parsed query-string parameter (key and value in
     * parallel plain arrays — no Collections Framework).
     */
    private static class QueryParams {
        private String[] keys = new String[4];
        private String[] values = new String[4];
        private int count = 0;

        void put(String key, String value) {
            if (count >= keys.length) {
                String[] grownKeys = new String[keys.length * 2];
                String[] grownValues = new String[values.length * 2];
                for (int i = 0; i < count; i++) {
                    grownKeys[i] = keys[i];
                    grownValues[i] = values[i];
                }
                keys = grownKeys;
                values = grownValues;
            }
            keys[count] = key;
            values[count] = value;
            count++;
        }

        boolean containsKey(String key) {
            for (int i = 0; i < count; i++) {
                if (keys[i].equals(key)) {
                    return true;
                }
            }
            return false;
        }

        String get(String key) {
            for (int i = 0; i < count; i++) {
                if (keys[i].equals(key)) {
                    return values[i];
                }
            }
            return null;
        }
    }

    /**
     * Parses a URL query string (keyword=...&type=...) into parallel
     * plain arrays.
     */
    private QueryParams parseQuery(HttpExchange exchange) {
        QueryParams query = new QueryParams();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return query;
        }
        String[] pairs = raw.split("&");
        for (int i = 0; i < pairs.length; i++) {
            int equals = pairs[i].indexOf('=');
            if (equals > 0) {
                String key = URLDecoder.decode(pairs[i].substring(0, equals),
                        StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pairs[i].substring(equals + 1),
                        StandardCharsets.UTF_8);
                query.put(key, value);
            }
        }
        return query;
    }

    private String errorJson(String message) {
        return JsonHelper.jsonObject("success", false, "message", message);
    }

    /**
     * Sends a JSON response with the given status code.
     */
    private void sendJson(HttpExchange exchange, int statusCode, String json)
            throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
