package com.wgblackmon.aihealthcare.web.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Admin log viewer at {@code /admin/logs}.
 *
 * <p>Reads the application log file and surfaces ERROR and WARN lines
 * so operational issues are visible without SSH access. Only accessible
 * to ADMIN users (enforced by SecurityConfig).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-01
 * @updated 2026-12-01
 */
@Slf4j
@Controller
public class AdminLogController {

    private static final int DEFAULT_LINES = 200;
    private static final int MAX_LINES = 1000;

    private final String logFilePath;

    public AdminLogController(@Value("${logging.file.name:logs/aihealthcare.log}") String logFilePath) {
        log.debug("AdminLogController() | logFilePath={}", logFilePath);
        this.logFilePath = logFilePath;
    }

    /**
     * Renders the log viewer page showing recent ERROR and WARN entries.
     *
     * @param level  filter: "ERROR", "WARN", or "ALL" (default "ERROR")
     * @param lines  how many recent log lines to scan (default 200, max 1000)
     * @param model  Thymeleaf model
     * @return template name
     */
    @GetMapping("/admin/logs")
    public String viewLogs(@RequestParam(defaultValue = "ERROR") String level,
                           @RequestParam(defaultValue = "200") int lines,
                           Model model) {
        log.debug("viewLogs() | level={}, lines={}", level, lines);

        int scanLines = Math.min(Math.max(lines, 1), MAX_LINES);
        List<LogEntry> entries = readLogEntries(scanLines, level);

        model.addAttribute("entries", entries);
        model.addAttribute("level", level);
        model.addAttribute("lines", scanLines);
        model.addAttribute("logFilePath", logFilePath);
        model.addAttribute("totalFound", entries.size());

        log.debug("viewLogs() | return=admin-logs, entries={}", entries.size());
        return "admin-logs";
    }

    private List<LogEntry> readLogEntries(int scanLines, String levelFilter) {
        log.debug("readLogEntries() | scanLines={}, levelFilter={}", scanLines, levelFilter);

        Path path = Paths.get(logFilePath);
        if (!Files.exists(path)) {
            log.warn("readLogEntries() | log file not found: {}", logFilePath);
            log.debug("readLogEntries() | return=empty");
            return Collections.emptyList();
        }

        List<String> allLines;
        try {
            allLines = Files.readAllLines(path);
        } catch (IOException e) {
            log.error("readLogEntries() | failed to read log file: {}", e.getMessage());
            log.debug("readLogEntries() | return=empty");
            return Collections.emptyList();
        }

        // Take the last N lines
        int start = Math.max(0, allLines.size() - scanLines);
        List<String> recent = allLines.subList(start, allLines.size());

        List<LogEntry> result = new ArrayList<>();
        for (String line : recent) {
            if (matchesFilter(line, levelFilter)) {
                result.add(parse(line));
            }
        }

        // Most recent first
        Collections.reverse(result);

        log.debug("readLogEntries() | return size={}", result.size());
        return result;
    }

    private boolean matchesFilter(String line, String levelFilter) {
        if ("ALL".equalsIgnoreCase(levelFilter)) {
            return line.contains(" ERROR ") || line.contains(" WARN ");
        }
        if ("ERROR".equalsIgnoreCase(levelFilter)) {
            return line.contains(" ERROR ");
        }
        if ("WARN".equalsIgnoreCase(levelFilter)) {
            return line.contains(" WARN ");
        }
        return false;
    }

    private LogEntry parse(String line) {
        // Spring Boot default log format:
        // 2026-12-01T11:53:16.694Z  ERROR ... [thread] logger : message
        String level = line.contains(" ERROR ") ? "ERROR" : "WARN";
        String timestamp = "";
        String logger = "";
        String message = line;

        try {
            // Extract timestamp (first token before space-space)
            int tsEnd = line.indexOf("  ");
            if (tsEnd > 0) {
                timestamp = line.substring(0, tsEnd).trim();
            }
            // Extract logger class (between last [ ] block and the colon)
            int bracketClose = line.lastIndexOf(']');
            int colon = line.indexOf(':', bracketClose);
            if (bracketClose > 0 && colon > bracketClose) {
                logger = line.substring(bracketClose + 1, colon).trim();
                // Strip package prefix — keep last two segments
                String[] parts = logger.split("\\.");
                if (parts.length >= 2) {
                    logger = parts[parts.length - 2] + "." + parts[parts.length - 1];
                }
                message = line.substring(colon + 1).trim();
            }
        } catch (Exception ignored) {
            // Raw line is good enough if parsing fails
        }

        return new LogEntry(timestamp, level, logger, message);
    }

    /** Immutable value object for a single log entry. */
    public record LogEntry(String timestamp, String level, String logger, String message) {}
}
