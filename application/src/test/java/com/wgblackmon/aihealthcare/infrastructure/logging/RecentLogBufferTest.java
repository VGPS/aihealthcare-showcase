package com.wgblackmon.aihealthcare.infrastructure.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RecentLogBuffer}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-08
 * @updated 2026-12-08
 */
class RecentLogBufferTest {

    private final RecentLogBuffer appender = new RecentLogBuffer();
    private final Logger logger = new LoggerContext().getLogger("com.example.Job");

    @BeforeEach
    void setUp() {
        RecentLogBuffer.clear();
        appender.start();
    }

    private void log(Level level, String thread, String msg, Throwable t) {
        LoggingEvent e = new LoggingEvent("fqcn", logger, level, msg, t, null);
        e.setThreadName(thread);
        appender.doAppend(e);
    }

    @Test
    void keepsInfoAndAbove_dropsDebug_andFiltersByThread() {
        log(Level.DEBUG, "scheduling-1", "noise", null);
        log(Level.INFO, "scheduling-1", "job started", null);
        log(Level.INFO, "http-1", "other thread", null);
        log(Level.ERROR, "scheduling-1", "job failed", new IllegalStateException("boom"));

        List<RecentLogBuffer.Entry> lines = RecentLogBuffer.recentForThread("scheduling-1", 10);

        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).text()).contains("INFO").contains("job started");
        assertThat(lines.get(1).text()).contains("ERROR").contains("job failed")
                .contains("java.lang.IllegalStateException: boom");
    }

    @Test
    void recentProblems_returnsOnlyWarnAndError() {
        log(Level.INFO, "a", "fine", null);
        log(Level.WARN, "b", "careful", null);
        log(Level.ERROR, "c", "broken", null);

        assertThat(RecentLogBuffer.recentProblems(10)).extracting(RecentLogBuffer.Entry::level)
                .containsExactly(Level.WARN, Level.ERROR);
    }

    @Test
    void evictsOldestWhenFull() {
        for (int i = 0; i < RecentLogBuffer.CAPACITY + 5; i++) {
            RecentLogBuffer.add(new RecentLogBuffer.Entry("t", Level.INFO, "line " + i));
        }

        List<RecentLogBuffer.Entry> lines = RecentLogBuffer.recentForThread("t", RecentLogBuffer.CAPACITY + 10);

        assertThat(lines).hasSize(RecentLogBuffer.CAPACITY);
        assertThat(lines.get(0).text()).isEqualTo("line 5");
    }
}
