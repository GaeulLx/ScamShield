package scamshield.api;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;

import com.sun.net.httpserver.HttpServer;

import scamshield.service.AdminManager;
import scamshield.service.ConnectionMapper;
import scamshield.service.EmergencyManager;
import scamshield.service.ReportManager;
import scamshield.service.ScamDetector;
import scamshield.storage.FileManager;

/**
 * Starts and manages the local HTTP server: binds to 127.0.0.1 only
 * (never all interfaces), registers every API route, and serves the
 * frontend files from the frontend/ directory with path-traversal
 * protection.
 *
 * This is a local prototype configuration, not a production hosting
 * setup.
 */
public class ApiServer {

    private final FileManager fileManager;
    private final ReportManager reportManager;
    private final ConnectionMapper connectionMapper;
    private final ScamDetector scamDetector;
    private final EmergencyManager emergencyManager;
    private final AdminManager adminManager;
    private final String frontendDirectory;
    private final int port;

    private HttpServer server;

    /**
     * @param fileManager      shared data owner
     * @param reportManager    report submission
     * @param connectionMapper intelligence search
     * @param scamDetector     detection
     * @param emergencyManager emergency mode
     * @param adminManager     admin authentication
     * @param frontendDirectory path to the frontend folder
     * @param port             local port (from config, default 8080)
     */
    public ApiServer(FileManager fileManager, ReportManager reportManager,
                     ConnectionMapper connectionMapper, ScamDetector scamDetector,
                     EmergencyManager emergencyManager, AdminManager adminManager,
                     String frontendDirectory, int port) {
        this.fileManager = fileManager;
        this.reportManager = reportManager;
        this.connectionMapper = connectionMapper;
        this.scamDetector = scamDetector;
        this.emergencyManager = emergencyManager;
        this.adminManager = adminManager;
        this.frontendDirectory = frontendDirectory;
        this.port = port;
    }

    /**
     * Starts the server on 127.0.0.1 and blocks until it is ready.
     *
     * @throws IOException when the port cannot be bound
     */
    public void startServer() throws IOException {
        RequestHandler handler = new RequestHandler(fileManager, reportManager,
                connectionMapper, scamDetector, emergencyManager, adminManager);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", handler);
        server.createContext("/", exchange -> serveFrontendFile(exchange));
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("ScamShield HTTP server running on http://127.0.0.1:"
                + port + "/");
    }

    /**
     * Stops the server.
     */
    public void stopServer() {
        if (server != null) {
            server.stop(0);
            System.out.println("ScamShield HTTP server stopped.");
        }
    }

    /**
     * @return the configured port.
     */
    public int getPort() {
        return port;
    }

    // ------------------------------------------------------------------
    // Frontend file serving
    // ------------------------------------------------------------------

    /**
     * Content types by file extension, stored as parallel plain
     * arrays (no Collections Framework), looked up with a linear
     * scan — the list is tiny.
     */
    private static final String[] TYPE_EXTENSIONS = {
            "html", "css", "js", "png", "jpg", "jpeg", "svg", "ico"
    };
    private static final String[] TYPE_VALUES = {
            "text/html", "text/css", "application/javascript", "image/png",
            "image/jpeg", "image/jpeg", "image/svg+xml", "image/x-icon"
    };

    /**
     * Looks up the content type for a file extension.
     */
    private static String contentTypeFor(String extension) {
        for (int i = 0; i < TYPE_EXTENSIONS.length; i++) {
            if (TYPE_EXTENSIONS[i].equals(extension)) {
                return TYPE_VALUES[i];
            }
        }
        return "application/octet-stream";
    }

    /**
     * Serves one frontend file. The requested path is resolved
     * against the frontend directory and canonicalised, and any path
     * that escapes that directory is refused — the classic ../
     * traversal attack never reaches the disk.
     */
    private void serveFrontendFile(com.sun.net.httpserver.HttpExchange exchange)
            throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/") || path.isEmpty()) {
            path = "/index.html";
        }
        // Strip parameters and normalise: no trailing slashes, no '..'.
        File root = new File(frontendDirectory).getCanonicalFile();
        File requested = new File(root, path.substring(1)).getCanonicalFile();
        if (!requested.getPath().startsWith(root.getPath())) {
            exchange.sendResponseHeaders(403, -1);
            exchange.close();
            return;
        }
        if (!requested.exists() || !requested.isFile()) {
            // Unknown non-API paths fall back to the landing page.
            requested = new File(root, "index.html");
            if (!requested.exists()) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
        }
        String name = requested.getName();
        int dot = name.lastIndexOf('.');
        String extension = dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
        String contentType = contentTypeFor(extension);
        byte[] bytes = readFile(requested);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
        exchange.close();
    }

    private byte[] readFile(File file) throws IOException {
        byte[] content = new byte[(int) file.length()];
        try (FileInputStream in = new FileInputStream(file)) {
            int offset = 0;
            while (offset < content.length) {
                int read = in.read(content, offset, content.length - offset);
                if (read < 0) {
                    break;
                }
                offset += read;
            }
        }
        return content;
    }
}
