package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Streams a DOL LCA disclosure {@code .xlsx} file to a local temp file,
 * computing its SHA-256 content hash while writing — never buffering the
 * full 150–240MB response body in memory.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class DolLcaDownloader {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(10);

    private final HttpClient httpClient;

    public DolLcaDownloader() {
        log.debug("DolLcaDownloader()");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /**
     * Downloads the file at {@code url} to a new temp file, returning the
     * local path and its SHA-256 hex digest. Returns {@code null} if the
     * remote returns a non-200 status (e.g. that quarter's file is not yet
     * published) — the caller falls back to the prior quarter's candidate.
     */
    public DownloadResult download(String url) throws IOException, InterruptedException, NoSuchAlgorithmException {
        log.debug("download() | url={}", url);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();

        Path tempFile = Files.createTempFile("h1b-lca-", ".xlsx");
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        log.debug("download() | status={}", response.statusCode());

        if (response.statusCode() != 200) {
            Files.deleteIfExists(tempFile);
            log.debug("download() | return=null (non-200)");
            return null;
        }

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (DigestInputStream digestStream = new DigestInputStream(response.body(), digest)) {
            Files.copy(digestStream, tempFile, StandardCopyOption.REPLACE_EXISTING);
        }

        String contentHash = HexFormat.of().formatHex(digest.digest());
        DownloadResult result = new DownloadResult(tempFile, contentHash);
        log.debug("download() | return={}", result);
        return result;
    }

    /** Local temp file path and SHA-256 hex content hash. */
    public record DownloadResult(Path path, String contentHash) {
    }
}
