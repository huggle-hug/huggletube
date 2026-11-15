package app.huggletube;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;
import org.schabi.newpipe.extractor.stream.AudioStream;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public final class HuggleTubeServer {
    private static final int PORT = Integer.parseInt(System.getProperty("huggletube.port", "8765"));
    private static final int MAX_BODY = 8 * 1024;
    private static final Gson GSON = new Gson();
    private static final Path FRONTEND = Path.of(
            System.getProperty("huggletube.frontend", "../frontend")
    ).toAbsolutePath().normalize();

    private HuggleTubeServer() {}

    public static void main(String[] args) throws IOException {
        NewPipe.init(new JdkDownloader());

        // Loopback-only by design: the helper is not exposed to the local network.
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
        server.createContext("/api/health", HuggleTubeServer::health);
        server.createContext("/api/extract", HuggleTubeServer::extract);
        server.createContext("/", HuggleTubeServer::staticFile);
        server.setExecutor(Executors.newFixedThreadPool(8));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
        server.start();
        System.out.println("HuggleTube is ready at http://127.0.0.1:" + PORT);
        System.out.println("Local helper only. Close this window to stop HuggleTube.");
    }

    private static boolean isExpectedHost(HttpExchange exchange) {
        String host = exchange.getRequestHeaders().getFirst("Host");
        return ("127.0.0.1:" + PORT).equals(host)
                || ("localhost:" + PORT).equalsIgnoreCase(host);
    }

    private static void health(HttpExchange exchange) throws IOException {
        if (!isExpectedHost(exchange)) {
            sendJson(exchange, 403, Map.of("error", "This local helper only accepts loopback requests."));
            return;
        }
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, Map.of("error", "Use GET for this endpoint."));
            return;
        }
        sendJson(exchange, 200, Map.of("ok", true, "service", "HuggleTube local extractor"));
    }

    private static void extract(HttpExchange exchange) throws IOException {
        if (!isExpectedHost(exchange)) {
            sendJson(exchange, 403, Map.of("error", "This local helper only accepts loopback requests."));
            return;
        }
        if (!"POST".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, Map.of("error", "Use POST with a JSON body."));
            return;
        }

        byte[] bytes = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
        if (bytes.length > MAX_BODY) {
            sendJson(exchange, 413, Map.of("error", "Request is too large."));
            return;
        }

        try {
            JsonObject input = JsonParser.parseString(
                    new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            String url = input.has("url") ? input.get("url").getAsString().trim() : "";
            validateYoutubeUrl(url);

            StreamInfo info = StreamInfo.getInfo(url);
            List<StreamChoice> streams = new ArrayList<>();
            for (VideoStream stream : info.getVideoStreams()) {
                if (stream.isUrl() && !stream.isVideoOnly()) {
                    streams.add(new StreamChoice(
                            stream.getContent(),
                            stream.getResolution(),
                            stream.getFormat() == null ? "Unknown" : stream.getFormat().toString(),
                            stream.getCodec(),
                            stream.getDeliveryMethod().name(),
                            false
                    ));
                }
            }

            List<AudioChoice> audio = new ArrayList<>();
            for (AudioStream stream : info.getAudioStreams()) {
                if (stream.isUrl()) {
                    audio.add(new AudioChoice(
                            stream.getContent(),
                            stream.getFormat() == null ? "Unknown" : stream.getFormat().toString(),
                            stream.getDeliveryMethod().name(),
                            stream.getAverageBitrate()
                    ));
                }
            }

            String thumbnail = info.getThumbnails().isEmpty()
                    ? "" : info.getThumbnails().get(0).getUrl();
            ExtractResult result = new ExtractResult(
                    info.getName(),
                    safe(info.getUploaderName()),
                    safe(thumbnail),
                    info.getDuration(),
                    safe(info.getOriginalUrl()),
                    streams,
                    audio,
                    streams.isEmpty()
                            ? "No direct progressive video stream was available. This video may require separate DASH audio/video tracks or a format the first player version does not yet support."
                            : ""
            );
            sendJson(exchange, 200, result);
        } catch (IllegalArgumentException badInput) {
            sendJson(exchange, 400, Map.of("error", safeMessage(badInput)));
        } catch (Exception extractionFailure) {
            sendJson(exchange, 502, Map.of(
                    "error", "NewPipe could not extract this video: " + safeMessage(extractionFailure)
            ));
        }
    }

    private static void validateYoutubeUrl(String value) {
        if (value.isBlank()) throw new IllegalArgumentException("Paste a YouTube video URL first.");
        URI uri;
        try {
            uri = URI.create(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("That does not look like a valid URL.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean allowedHost = host.equals("youtu.be")
                || host.equals("youtube.com")
                || host.endsWith(".youtube.com")
                || host.equals("youtube-nocookie.com")
                || host.endsWith(".youtube-nocookie.com");
        if (!(scheme.equals("https") || scheme.equals("http")) || !allowedHost) {
            throw new IllegalArgumentException("For safety, HuggleTube currently accepts YouTube links only.");
        }
    }

    private static void staticFile(HttpExchange exchange) throws IOException {
        if (!isExpectedHost(exchange)) {
            sendText(exchange, 403, "Loopback requests only", "text/plain; charset=utf-8");
            return;
        }
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method not allowed", "text/plain; charset=utf-8");
            return;
        }
        String requestPath = exchange.getRequestURI().getPath();
        if (requestPath.equals("/")) requestPath = "/index.html";
        Path target = FRONTEND.resolve(requestPath.substring(1)).normalize();
        if (!target.startsWith(FRONTEND) || !Files.isRegularFile(target)) {
            sendText(exchange, 404, "Not found", "text/plain; charset=utf-8");
            return;
        }
        String type = Files.probeContentType(target);
        if (type == null) type = "application/octet-stream";
        if (type.equals("text/html") || type.equals("text/css") || type.contains("javascript")) {
            type += "; charset=utf-8";
        }
        byte[] content = Files.readAllBytes(target);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("Content-Security-Policy",
                "default-src 'self' https: data:; media-src https: blob:; img-src https: data:; "
                + "style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'");
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, content.length);
        exchange.getResponseBody().write(content);
        exchange.close();
    }

    private static void sendJson(HttpExchange exchange, int status, Object value) throws IOException {
        byte[] data = GSON.toJson(value).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, data.length);
        exchange.getResponseBody().write(data);
        exchange.close();
    }

    private static void sendText(HttpExchange exchange, int status, String value, String type)
            throws IOException {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, data.length);
        exchange.getResponseBody().write(data);
        exchange.close();
    }

    private static String safe(String value) { return value == null ? "" : value; }
    private static String safeMessage(Throwable error) {
        return error.getMessage() == null ? "Unknown extraction error." : error.getMessage();
    }

    private record StreamChoice(String url, String resolution, String format, String codec,
                                String delivery, boolean videoOnly) {}
    private record AudioChoice(String url, String format, String delivery, int bitrate) {}
    private record ExtractResult(String title, String uploader, String thumbnail, long duration,
                                 String originalUrl, List<StreamChoice> streams,
                                 List<AudioChoice> audioStreams, String notice) {}
}