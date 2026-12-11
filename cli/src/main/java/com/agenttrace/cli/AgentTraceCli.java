package com.agenttrace.cli;

import com.agenttrace.cli.format.JsonReportFormatter;
import com.agenttrace.cli.format.MarkdownReportFormatter;
import com.agenttrace.cli.format.ReportFormatter;
import com.agenttrace.cli.format.SarifReportFormatter;
import com.agenttrace.cli.format.TextReportFormatter;
import com.agenttrace.core.config.AgentTraceConfig;
import com.agenttrace.core.config.AgentTraceConfigException;
import com.agenttrace.core.config.AgentTraceConfigLoader;
import com.agenttrace.core.engine.Tier1RuleEngine;
import com.agenttrace.core.model.DiffFileChunk;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.Tier1AuditReport;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * Standalone picocli CLI entry point for running AgentTrace Tier 1 AST integrity checks locally or in CI.
 */
@Command(
        name = "agenttrace",
        mixinStandardHelpOptions = true,
        version = "AgentTrace CLI 1.0.0",
        description = "Deterministic AST & security integrity gate for Java/Spring pull requests.",
        subcommands = {AgentTraceCli.CheckCommand.class}
)
public class AgentTraceCli implements Runnable {

    @Override
    public void run() {
        CommandLine.usage(this, System.out);
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new AgentTraceCli()).execute(args);
        System.exit(exitCode);
    }

    @Command(
            name = "check",
            mixinStandardHelpOptions = true,
            description = "Run Tier-1 rules against a local git diff range (<base>..<head>)."
    )
    public static class CheckCommand implements Callable<Integer> {

        public enum OutputFormat {
            TEXT, JSON, SARIF, MARKDOWN
        }

        public enum FailSeverity {
            CRITICAL, WARNING, INFO, NONE
        }

        @Parameters(
                index = "0",
                arity = "0..1",
                paramLabel = "<base>..<head>",
                description = "Git diff range (e.g., main..HEAD or origin/main..feature)."
        )
        private String range;

        @Option(names = {"--repo"}, defaultValue = ".", description = "Path to local git repository (default: .)")
        private Path repoDir;

        @Option(names = {"--format"}, defaultValue = "text", description = "Output format: text, json, sarif, markdown (default: text)")
        private String formatRaw;

        @Option(names = {"--fail-on"}, description = "Exit 1 if any finding meets severity: critical, warning, info, none (overrides .agenttrace.yml failOn)")
        private String failOnRaw;

        @Option(names = {"--config"}, description = "Optional path to .agenttrace.yml (default: <repo>/.agenttrace.yml if present)")
        private Path configFile;

        @Option(names = {"--out"}, description = "Optional file path to write output instead of/in addition to stdout")
        private Path outputFile;

        @Override
        public Integer call() {
            if (range == null || range.isBlank()) {
                System.err.println("Error: Missing diff range <base>..<head> (example: agenttrace check main..HEAD)");
                return 2;
            }

            String[] refs = parseRange(range);
            if (refs == null) {
                System.err.println("Error: Invalid range '" + range + "'. Expected <base>..<head> or <base>...<head>");
                return 2;
            }

            OutputFormat format;
            try {
                format = OutputFormat.valueOf(formatRaw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                System.err.println("Error: Unsupported format '" + formatRaw + "'. Use text, json, sarif, or markdown.");
                return 2;
            }

            AgentTraceConfig config;
            try {
                AgentTraceConfigLoader configLoader = new AgentTraceConfigLoader();
                config = (configFile != null) ? configLoader.load(configFile) : configLoader.loadIfPresent(repoDir);
            } catch (AgentTraceConfigException e) {
                System.err.println(e.getMessage());
                return 2;
            }

            FailSeverity failOn;
            if (failOnRaw != null && !failOnRaw.isBlank()) {
                try {
                    failOn = FailSeverity.valueOf(failOnRaw.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    System.err.println("Error: Unsupported --fail-on '" + failOnRaw + "'. Use critical, warning, info, or none.");
                    return 2;
                }
            } else if (config.failOnNone()) {
                failOn = FailSeverity.NONE;
            } else if (config.failOn() != null) {
                failOn = FailSeverity.valueOf(config.failOn().name());
            } else {
                failOn = FailSeverity.WARNING;
            }

            try {
                GitDiffLoader loader = new GitDiffLoader();
                List<DiffFileChunk> chunks = loader.loadChanges(repoDir, refs[0], refs[1]);

                Tier1RuleEngine engine = new Tier1RuleEngine();
                Tier1AuditReport report = engine.evaluate(refs[0], refs[1], chunks, config);

                ReportFormatter formatter = switch (format) {
                    case TEXT -> new TextReportFormatter(config.maxFindingsShown());
                    case JSON -> new JsonReportFormatter();
                    case SARIF -> new SarifReportFormatter();
                    case MARKDOWN -> new MarkdownReportFormatter(config.maxFindingsShown());
                };

                String rendered = formatter.format(report);
                if (outputFile != null) {
                    Path parent = outputFile.toAbsolutePath().getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }
                    Files.writeString(outputFile, rendered, StandardCharsets.UTF_8);
                } else {
                    System.out.print(rendered);
                }

                if (failOn == FailSeverity.NONE) {
                    return 0;
                }

                RiskSeverity threshold = RiskSeverity.valueOf(failOn.name());
                return report.hasFindingAtLeast(threshold) ? 1 : 0;
            } catch (Exception e) {
                System.err.println("AgentTrace CLI failed: " + e.getMessage());
                return 2;
            }
        }

        private String[] parseRange(String raw) {
            if (raw.contains("...")) {
                String[] parts = raw.split("\\.\\.\\.", 2);
                if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                    return parts;
                }
                return null;
            }
            if (raw.contains("..")) {
                String[] parts = raw.split("\\.\\.", 2);
                if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                    return parts;
                }
                return null;
            }
            return null;
        }
    }
}
