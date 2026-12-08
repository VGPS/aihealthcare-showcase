package com.wgblackmon.aihealthcare.infrastructure.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Logback appender that keeps the most recent INFO-and-above log lines in memory so a
 * failure alert can include the log leading up to the failure.
 *
 * <p>Registered in {@code logback-spring.xml}. Logback, not Spring, creates appenders,
 * so the buffer is a static ring buffer shared with the alert adapter. Each entry records
 * its thread name, which lets an alert show only the lines from the job that failed.
 * DEBUG lines are not kept (the root level is INFO and DEBUG would crowd out context).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-08
 * @updated 2026-12-08
 */
public class RecentLogBuffer extends AppenderBase<ILoggingEvent> {

    /** One formatted log entry (may span several lines when it carries a stack trace). */
    public record Entry(String thread, Level level, String text) {}

    static final int CAPACITY = 3000;
    private static final int MAX_TRACE_LINES = 25;
    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private static final Deque<Entry> BUFFER = new ArrayDeque<>(CAPACITY);

    @Override
    protected void append(ILoggingEvent event) {
        if (!event.getLevel().isGreaterOrEqual(Level.INFO)) {
            return;
        }
        StringBuilder sb = new StringBuilder()
                .append(TS.format(Instant.ofEpochMilli(event.getTimeStamp()))).append(' ')
                .append(String.format("%-5s", event.getLevel())).append(" [").append(event.getThreadName()).append("] ")
                .append(shortLogger(event.getLoggerName())).append(" : ").append(event.getFormattedMessage());
        IThrowableProxy tp = event.getThrowableProxy();
        if (tp != null) {
            String[] trace = ThrowableProxyUtil.asString(tp).split("\\R");
            for (int i = 0; i < Math.min(trace.length, MAX_TRACE_LINES); i++) {
                sb.append('\n').append(trace[i]);
            }
            if (trace.length > MAX_TRACE_LINES) {
                sb.append("\n\t... ").append(trace.length - MAX_TRACE_LINES).append(" more lines");
            }
        }
        add(new Entry(event.getThreadName(), event.getLevel(), sb.toString()));
    }

    /** Adds an entry, evicting the oldest when full. Package-visible for tests. */
    static void add(Entry entry) {
        synchronized (BUFFER) {
            if (BUFFER.size() >= CAPACITY) {
                BUFFER.removeFirst();
            }
            BUFFER.addLast(entry);
        }
    }

    /** Returns up to {@code max} most recent entries logged on {@code threadName}, oldest first. */
    public static List<Entry> recentForThread(String threadName, int max) {
        List<Entry> out = new ArrayList<>();
        synchronized (BUFFER) {
            var it = BUFFER.descendingIterator();
            while (it.hasNext() && out.size() < max) {
                Entry e = it.next();
                if (e.thread().equals(threadName)) {
                    out.add(0, e);
                }
            }
        }
        return out;
    }

    /** Returns up to {@code max} most recent WARN/ERROR entries from any thread, oldest first. */
    public static List<Entry> recentProblems(int max) {
        List<Entry> out = new ArrayList<>();
        synchronized (BUFFER) {
            var it = BUFFER.descendingIterator();
            while (it.hasNext() && out.size() < max) {
                Entry e = it.next();
                if (e.level().isGreaterOrEqual(Level.WARN)) {
                    out.add(0, e);
                }
            }
        }
        return out;
    }

    /** Clears the buffer. For tests only. */
    static void clear() {
        synchronized (BUFFER) {
            BUFFER.clear();
        }
    }

    private static String shortLogger(String name) {
        int dot = name == null ? -1 : name.lastIndexOf('.');
        return dot < 0 ? String.valueOf(name) : name.substring(dot + 1);
    }
}
