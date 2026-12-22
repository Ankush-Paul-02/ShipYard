package com.example.shipyard.core.health;

import com.example.shipyard.core.port.LogPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class HttpHealthChecker {

    private static final int MAX_ATTEMPTS = 10;
    private static final Duration RETRY_DELAY = Duration.ofSeconds(2);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(3);

    private final LogPublisher logPublisher;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(REQUEST_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /**
     * Polls Traefik at http://localhost with the project's Host header
     * until it returns a 2xx or 3xx status code, or retries are exhausted.
     */
    public boolean waitUntilHealthy(UUID deploymentId, String subdomain, String path) {
        String hostHeader = subdomain + ".localhost";
        String targetPath = (path == null || path.isBlank()) ? "/" : (path.startsWith("/") ? path : "/" + path);
        URI uri = URI.create("http://" + hostHeader + targetPath);

        logPublisher.publish(deploymentId, "[SHIPYARD] Running health check on " + uri);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(REQUEST_TIMEOUT)
                        .GET()
                        .build();

                HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
                int code = response.statusCode();

                if (code >= 200 && code < 400) {
                    logPublisher.publish(deploymentId,
                            "[SHIPYARD] Health check passed (HTTP " + code + ") on attempt " + attempt + "/" + MAX_ATTEMPTS);
                    return true;
                }

                logPublisher.publish(deploymentId,
                        "[SHIPYARD] Health check attempt " + attempt + "/" + MAX_ATTEMPTS + " returned HTTP " + code);
            } catch (Exception e) {
                logPublisher.publish(deploymentId,
                        "[SHIPYARD] Health check attempt " + attempt + "/" + MAX_ATTEMPTS + " pending: " + e.getMessage());
            }

            if (attempt < MAX_ATTEMPTS) {
                try {
                    Thread.sleep(RETRY_DELAY);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }

        return false;
    }
}