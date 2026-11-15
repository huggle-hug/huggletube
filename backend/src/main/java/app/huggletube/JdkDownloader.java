package app.huggletube;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Small Java 17 HTTP downloader; no external HTTP service or telemetry. */
public final class JdkDownloader extends Downloader {
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Override
    public Response execute(Request request) throws IOException, ReCaptchaException {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(request.url()))
                    .timeout(Duration.ofSeconds(35));

            Map<String, List<String>> headers = request.headers();
            if (headers != null) {
                headers.forEach((name, values) -> {
                    if (name == null || values == null) return;
                    String lower = name.toLowerCase();
                    // These are controlled by java.net.http and cannot safely be overridden.
                    if (lower.equals("host") || lower.equals("content-length")
                            || lower.equals("connection") || lower.startsWith(":")) return;
                    for (String value : values) {
                        if (value != null) builder.header(name, value);
                    }
                });
            }

            byte[] body = request.dataToSend();
            String method = request.httpMethod();
            builder.method(method, body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofByteArray(body));

            HttpResponse<String> response = client.send(
                    builder.build(), HttpResponse.BodyHandlers.ofString());
            return new Response(
                    response.statusCode(),
                    "",
                    response.headers().map(),
                    response.body(),
                    response.uri().toString()
            );
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("The extraction request was interrupted.", interrupted);
        } catch (IllegalArgumentException invalidRequest) {
            throw new IOException("The extractor created an invalid HTTP request.", invalidRequest);
        }
    }
}