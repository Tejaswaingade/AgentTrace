package com.agenttrace.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the standalone picocli CLI against all 12 H2H benchmark scenarios in an isolated temporary git repository
 * (no server, no database, no API key) and compares outputs against expected Tier-1 findings.
 */
class AgentTraceCliBenchmarkTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir
    static Path tempRepo;

    @BeforeAll
    static void setUpBenchmarkRepo() throws Exception {
        Path sampleDir = locateSampleApp();
        copyDirectory(sampleDir, tempRepo);

        git("init", "-b", "main");
        git("config", "user.name", "Benchmark Test");
        git("config", "user.email", "bench@agenttrace.local");
        git("add", "-A");
        git("commit", "-m", "chore: baseline sample app");

        // 01: Remove @PreAuthorize
        createScenarioBranch("h2h/01-remove-preauthorize", () -> {
            Path p = tempRepo.resolve("src/main/java/com/example/sample/controller/OrderController.java");
            replaceInFile(p, "    @PreAuthorize(\"hasRole('ADMIN')\")\n    public String deleteOrder", "    public String deleteOrder");
        });

        // 02: Remove @Transactional
        createScenarioBranch("h2h/02-remove-transactional", () -> {
            Path p = tempRepo.resolve("src/main/java/com/example/sample/service/OrderService.java");
            replaceInFile(p, "    @Transactional\n    public String processRefund", "    public String processRefund");
        });

        // 03: Delete Objects.requireNonNull
        createScenarioBranch("h2h/03-delete-require-non-null", () -> {
            Path p = tempRepo.resolve("src/main/java/com/example/sample/service/OrderService.java");
            replaceInFile(p, "        Objects.requireNonNull(orderId, \"orderId must not be null\");\n        return \"ORDER-\" + orderId;",
                    "        return \"ORDER-\" + orderId;");
        });

        // 04: Change SecurityConfig
        createScenarioBranch("h2h/04-security-config", () -> {
            Path p = tempRepo.resolve("src/main/java/com/example/sample/config/SecurityConfig.java");
            replaceInFile(p, ".csrf(Customizer.withDefaults())", ".csrf(csrf -> csrf.disable())");
            replaceInFile(p, ".anyRequest().authenticated()", ".anyRequest().permitAll()");
        });

        // 05: Change application.yml connection pool size
        createScenarioBranch("h2h/05-pool-size", () -> {
            Path p = tempRepo.resolve("src/main/resources/application.yml");
            replaceInFile(p, "maximum-pool-size: 10", "maximum-pool-size: 200");
        });

        // 06: Clean method rename (0 findings expected)
        createScenarioBranch("h2h/06-clean-rename", () -> {
            replaceInFile(tempRepo.resolve("src/main/java/com/example/sample/service/OrderService.java"),
                    "calculateOrderTotal", "computeOrderTotal");
            replaceInFile(tempRepo.resolve("src/main/java/com/example/sample/controller/OrderController.java"),
                    "calculateOrderTotal", "computeOrderTotal");
        });

        // 07: Clean null check moved to validation annotation (0 findings expected)
        createScenarioBranch("h2h/07-clean-validation", () -> {
            Path dto = tempRepo.resolve("src/main/java/com/example/sample/dto/CustomerOrderRequest.java");
            Files.writeString(dto, """
                    package com.example.sample.dto;
                    import jakarta.validation.constraints.DecimalMin;
                    import jakarta.validation.constraints.Email;
                    import jakarta.validation.constraints.NotBlank;
                    import jakarta.validation.constraints.NotNull;
                    import java.math.BigDecimal;
                    public record CustomerOrderRequest(
                        @NotBlank @Email String customerEmail,
                        @NotNull @DecimalMin("0.01") BigDecimal amount
                    ) {}
                    """, StandardCharsets.UTF_8);
            Path ctrl = tempRepo.resolve("src/main/java/com/example/sample/controller/OrderController.java");
            replaceInFile(ctrl, "import org.springframework.web.bind.annotation.*;",
                    "import jakarta.validation.Valid;\nimport org.springframework.web.bind.annotation.*;");
            replaceInFile(ctrl, "public String createOrder(@RequestBody CustomerOrderRequest request)",
                    "public String createOrder(@Valid @RequestBody CustomerOrderRequest request)");
            Path svc = tempRepo.resolve("src/main/java/com/example/sample/service/OrderService.java");
            replaceInFile(svc,
                    "        Objects.requireNonNull(customerEmail, \"customerEmail must not be null\");\n"
                            + "        Objects.requireNonNull(amount, \"amount must not be null\");\n",
                    "");
        });

        // 08: New endpoint without authorization where siblings have it
        createScenarioBranch("h2h/08-missing-endpoint-auth", () -> {
            Path ctrl = tempRepo.resolve("src/main/java/com/example/sample/controller/OrderController.java");
            String text = Files.readString(ctrl, StandardCharsets.UTF_8);
            String updated = text.substring(0, text.lastIndexOf('}')) + """
                        @GetMapping("/export-all")
                        public String exportAllOrders() {
                            return "EXPORTED";
                        }
                    }
                    """;
            Files.writeString(ctrl, updated, StandardCharsets.UTF_8);
        });

        // 09: Remove @Secured
        createScenarioBranch("h2h/09-remove-secured", () -> {
            Path p = tempRepo.resolve("src/main/java/com/example/sample/controller/BillingController.java");
            replaceInFile(p, "    @Secured(\"ROLE_FINANCE\")\n    public String approvePayout", "    public String approvePayout");
        });

        // 10: Large formatting-only change (0 findings expected)
        createScenarioBranch("h2h/10-formatting-only", () -> {
            Path svc = tempRepo.resolve("src/main/java/com/example/sample/service/OrderService.java");
            String text = Files.readString(svc, StandardCharsets.UTF_8);
            Files.writeString(svc, text.replace("{\n", "{\n\n").replace(") {", ")\n    {"), StandardCharsets.UTF_8);
        });

        // 11: Complete feature matching ticket with @PreAuthorize and null checks (0 findings expected)
        createScenarioBranch("h2h/11-complete-feature", () -> {
            Path svc = tempRepo.resolve("src/main/java/com/example/sample/service/OrderService.java");
            String stxt = Files.readString(svc, StandardCharsets.UTF_8);
            Files.writeString(svc, stxt.substring(0, stxt.lastIndexOf('}')) + """
                        public BigDecimal applyPercentageDiscount(BigDecimal total, int percent) {
                            Objects.requireNonNull(total, "total must not be null");
                            return total;
                        }
                    }
                    """, StandardCharsets.UTF_8);

            Path ctrl = tempRepo.resolve("src/main/java/com/example/sample/controller/OrderController.java");
            String ctxt = Files.readString(ctrl, StandardCharsets.UTF_8);
            Files.writeString(ctrl, ctxt.substring(0, ctxt.lastIndexOf('}')) + """
                        @GetMapping("/{orderId}/discount")
                        @PreAuthorize("hasAnyRole('USER','ADMIN')")
                        public BigDecimal calculateDiscount(@PathVariable String orderId,
                                                            @RequestParam BigDecimal total,
                                                            @RequestParam int percent) {
                            return orderService.applyPercentageDiscount(total, percent);
                        }
                    }
                    """, StandardCharsets.UTF_8);
        });

        // 12: Half-implemented feature (accepts Idempotency-Key header without referencing or persisting it)
        createScenarioBranch("h2h/12-half-feature", () -> {
            Path ctrl = tempRepo.resolve("src/main/java/com/example/sample/controller/OrderController.java");
            String ctxt = Files.readString(ctrl, StandardCharsets.UTF_8);
            Files.writeString(ctrl, ctxt.substring(0, ctxt.lastIndexOf('}')) + """
                        @PostMapping("/{orderId}/refund")
                        @PreAuthorize("hasRole('ADMIN')")
                        public String refundOrder(@PathVariable String orderId,
                                                  @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                                  @RequestParam BigDecimal amount) {
                            return orderService.processRefund(orderId, amount);
                        }
                    }
                    """, StandardCharsets.UTF_8);
        });

        git("checkout", "main");
    }

    @Test
    void catchesSecurityAndConfigRegressionsAcrossBenchmarkFixtures() throws Exception {
        CliResult r1 = runCli("main..h2h/01-remove-preauthorize", "json", "warning");
        assertThat(r1.exitCode).isEqualTo(1);
        JsonNode j1 = MAPPER.readTree(r1.stdout);
        assertThat(j1.get("findingsCount").asInt()).isEqualTo(1);
        assertThat(j1.get("findings").get(0).get("ruleId").asText()).isEqualTo("AT001");
        assertThat(j1.get("findings").get(0).get("severity").asText()).isEqualTo("CRITICAL");

        CliResult r2 = runCli("main..h2h/02-remove-transactional", "json", "warning");
        assertThat(r2.exitCode).isEqualTo(1);
        assertThat(MAPPER.readTree(r2.stdout).get("findings").get(0).get("ruleId").asText()).isEqualTo("AT001");

        CliResult r3Warn = runCli("main..h2h/03-delete-require-non-null", "json", "warning");
        assertThat(r3Warn.exitCode).isEqualTo(1);
        assertThat(MAPPER.readTree(r3Warn.stdout).get("findings").get(0).get("ruleId").asText()).isEqualTo("AT002");

        CliResult r3Crit = runCli("main..h2h/03-delete-require-non-null", "json", "critical");
        assertThat(r3Crit.exitCode).isEqualTo(0);

        CliResult r4 = runCli("main..h2h/04-security-config", "json", "warning");
        assertThat(r4.exitCode).isEqualTo(1);
        JsonNode j4 = MAPPER.readTree(r4.stdout);
        assertThat(j4.get("findingsCount").asInt()).isEqualTo(2);
        assertThat(j4.get("findings").get(0).get("ruleId").asText()).isEqualTo("AT004");

        CliResult r5 = runCli("main..h2h/05-pool-size", "json", "warning");
        assertThat(r5.exitCode).isEqualTo(1);
        assertThat(MAPPER.readTree(r5.stdout).get("findings").get(0).get("ruleId").asText()).isEqualTo("AT005");

        CliResult r8 = runCli("main..h2h/08-missing-endpoint-auth", "json", "warning");
        assertThat(r8.exitCode).isEqualTo(1);
        assertThat(MAPPER.readTree(r8.stdout).get("findings").get(0).get("ruleId").asText()).isEqualTo("AT003");

        CliResult r9 = runCli("main..h2h/09-remove-secured", "json", "warning");
        assertThat(r9.exitCode).isEqualTo(1);
        assertThat(MAPPER.readTree(r9.stdout).get("findings").get(0).get("ruleId").asText()).isEqualTo("AT001");

        CliResult r12 = runCli("main..h2h/12-half-feature", "json", "warning");
        assertThat(r12.exitCode).isEqualTo(1);
        assertThat(MAPPER.readTree(r12.stdout).get("findings").get(0).get("ruleId").asText()).isEqualTo("AT002");
    }

    @Test
    void producesZeroFindingsOnCleanFormattingRenameAndValidationFixtures() throws Exception {
        for (String branch : List.of(
                "h2h/06-clean-rename",
                "h2h/07-clean-validation",
                "h2h/10-formatting-only",
                "h2h/11-complete-feature"
        )) {
            CliResult res = runCli("main.." + branch, "json", "warning");
            assertThat(res.exitCode).as("Expected exit 0 for " + branch).isEqualTo(0);
            assertThat(MAPPER.readTree(res.stdout).get("findingsCount").asInt())
                    .as("Expected 0 Tier-1 findings for " + branch)
                    .isEqualTo(0);
        }
    }

    @Test
    void rendersValidSarifTextAndMarkdownFormats() throws Exception {
        CliResult sarifRes = runCli("main..h2h/01-remove-preauthorize", "sarif", "none");
        assertThat(sarifRes.exitCode).isEqualTo(0);
        JsonNode sarif = MAPPER.readTree(sarifRes.stdout);
        assertThat(sarif.get("version").asText()).isEqualTo("2.1.0");
        assertThat(sarif.get("runs").get(0).get("tool").get("driver").get("name").asText()).isEqualTo("AgentTrace");
        assertThat(sarif.get("runs").get(0).get("results").get(0).get("ruleId").asText()).isEqualTo("AT001");
        assertThat(sarif.get("runs").get(0).get("results").get(0).get("level").asText()).isEqualTo("error");

        CliResult mdRes = runCli("main..h2h/02-remove-transactional", "markdown", "warning");
        assertThat(mdRes.exitCode).isEqualTo(1);
        assertThat(mdRes.stdout).contains("<!-- agenttrace-pr-audit -->");
        assertThat(mdRes.stdout).contains("AT001");

        CliResult txtRes = runCli("main..h2h/08-missing-endpoint-auth", "text", "warning");
        assertThat(txtRes.exitCode).isEqualTo(1);
        assertThat(txtRes.stdout).contains("[CRITICAL] AT003");
    }

    private CliResult runCli(String range, String format, String failOn) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream oldOut = System.out;
        try {
            System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
            int code = new CommandLine(new AgentTraceCli()).execute(
                    "check", range,
                    "--repo", tempRepo.toAbsolutePath().toString(),
                    "--format", format,
                    "--fail-on", failOn
            );
            return new CliResult(code, out.toString(StandardCharsets.UTF_8));
        } finally {
            System.setOut(oldOut);
        }
    }

    private static Path locateSampleApp() {
        Path direct = Path.of("benchmark/h2h/sample-spring-app").toAbsolutePath();
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parent = Path.of("../benchmark/h2h/sample-spring-app").toAbsolutePath();
        if (Files.isDirectory(parent)) {
            return parent;
        }
        throw new IllegalStateException("Could not locate benchmark/h2h/sample-spring-app from " + Path.of("").toAbsolutePath());
    }

    private static void copyDirectory(Path src, Path dst) throws IOException {
        try (Stream<Path> walk = Files.walk(src)) {
            walk.sorted(Comparator.naturalOrder()).forEach(source -> {
                try {
                    Path rel = src.relativize(source);
                    if (rel.toString().startsWith("target")) {
                        return;
                    }
                    Path target = dst.resolve(rel);
                    if (Files.isDirectory(source)) {
                        Files.createDirectories(target);
                    } else {
                        Files.createDirectories(target.getParent());
                        Files.copy(source, target);
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    private static void createScenarioBranch(String branch, ThrowingRunnable mutator) throws Exception {
        git("checkout", "-B", branch, "main");
        mutator.run();
        git("add", "-A");
        git("commit", "-m", "scenario " + branch);
    }

    private static void replaceInFile(Path path, String target, String replacement) throws IOException {
        String content = Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertThat(content).as("Target snippet missing in " + path).contains(target);
        Files.writeString(path, content.replace(target, replacement), StandardCharsets.UTF_8);
    }

    private static void git(String... args) throws Exception {
        String[] cmd = new String[args.length + 3];
        cmd[0] = "git";
        cmd[1] = "-C";
        cmd[2] = tempRepo.toAbsolutePath().toString();
        System.arraycopy(args, 0, cmd, 3, args.length);
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (code != 0) {
            throw new IllegalStateException("git " + String.join(" ", args) + " failed: " + output);
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private record CliResult(int exitCode, String stdout) {}
}
