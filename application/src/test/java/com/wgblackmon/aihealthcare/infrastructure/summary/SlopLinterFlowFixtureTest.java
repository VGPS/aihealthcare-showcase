package com.wgblackmon.aihealthcare.infrastructure.summary;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fixture-driven regression test for the sentence-flow rules (long-sentence, comma-dense)
 * in {@link SlopLinter}.
 *
 * Reads {@code lint-samples/flow-samples.txt}, where each sample declares how many
 * long-sentence and comma-dense findings it must produce. Includes clean text and boundary
 * cases so a threshold change that starts flagging good prose fails here.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class SlopLinterFlowFixtureTest {

    private record Sample(String name, int expectedLong, int expectedComma, String text) {}

    private final SlopLinter linter = new SlopLinter(SlopLinter.DEFAULT_BANNED_PHRASES);

    @TestFactory
    Stream<DynamicTest> flowSamples() throws IOException {
        return loadSamples().stream().map(s -> DynamicTest.dynamicTest(s.name(), () -> {
            SlopLinter.LintResult result = linter.lintWiki(s.text());
            long longCount = result.findings().stream()
                    .filter(f -> f.rule().equals("long-sentence")).count();
            long commaCount = result.findings().stream()
                    .filter(f -> f.rule().equals("comma-dense")).count();
            assertThat(longCount)
                    .as("long-sentence findings for %s: %s", s.name(), result.findings())
                    .isEqualTo(s.expectedLong());
            assertThat(commaCount)
                    .as("comma-dense findings for %s: %s", s.name(), result.findings())
                    .isEqualTo(s.expectedComma());
        }));
    }

    private static List<Sample> loadSamples() throws IOException {
        try (InputStream in = SlopLinterFlowFixtureTest.class
                .getResourceAsStream("/lint-samples/flow-samples.txt")) {
            assertThat(in).as("fixture file on classpath").isNotNull();
            String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R");
            List<Sample> out = new ArrayList<>();
            String name = null;
            int expLong = 0;
            int expComma = 0;
            StringBuilder body = new StringBuilder();
            for (String line : lines) {
                if (line.startsWith("=== ")) {
                    if (name != null) {
                        out.add(new Sample(name, expLong, expComma, body.toString().trim()));
                    }
                    String[] parts = line.substring(4).split("\\|");
                    name = parts[0].trim();
                    expLong = Integer.parseInt(parts[1].trim().substring("long=".length()));
                    expComma = Integer.parseInt(parts[2].trim().substring("comma=".length()));
                    body.setLength(0);
                } else if (name != null) {
                    body.append(line).append('\n');
                }
            }
            if (name != null) {
                out.add(new Sample(name, expLong, expComma, body.toString().trim()));
            }
            return out;
        }
    }
}
