package com.agenttrace.core.engine;

import com.agenttrace.core.model.ChangeType;
import com.agenttrace.core.model.DiffFileChunk;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.Tier1AuditReport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class Tier1RuleEngineTest {

    private final Tier1RuleEngine engine = new Tier1RuleEngine();

    @Test
    void detectsStrippedPreAuthorizeAndTransactional() {
        String oldCode = """
                package com.example;
                import org.springframework.security.access.prepost.PreAuthorize;
                import org.springframework.transaction.annotation.Transactional;
                public class OrderController {
                    @PreAuthorize("hasRole('ADMIN')")
                    @Transactional
                    public void deleteOrder(String id) {}
                }
                """;
        String newCode = """
                package com.example;
                public class OrderController {
                    public void deleteOrder(String id) {}
                }
                """;

        Tier1AuditReport report = engine.evaluate("main", "head", List.of(
                new DiffFileChunk("src/main/java/com/example/OrderController.java", ChangeType.MODIFIED, oldCode, newCode)
        ));

        assertThat(report.findings()).hasSize(2);
        assertThat(report.findings()).allMatch(f -> f.ruleId().equals("AT001") && f.severity() == RiskSeverity.CRITICAL);
    }

    @Test
    void suppressesDroppedNullCheckWhenMovedToBeanValidation() {
        String oldDto = "public record Req(String email) {}\n";
        String newDto = """
                import jakarta.validation.constraints.NotBlank;
                public record Req(@NotBlank String email) {}
                """;
        String oldSvc = """
                import java.util.Objects;
                public class Svc {
                    public void create(String email) {
                        Objects.requireNonNull(email);
                    }
                }
                """;
        String newSvc = """
                public class Svc {
                    public void create(String email) {}
                }
                """;

        Tier1AuditReport report = engine.evaluate("main", "head", List.of(
                new DiffFileChunk("src/main/java/com/example/Req.java", ChangeType.MODIFIED, oldDto, newDto),
                new DiffFileChunk("src/main/java/com/example/Svc.java", ChangeType.MODIFIED, oldSvc, newSvc)
        ));

        assertThat(report.findings()).isEmpty();
    }

    @Test
    void detectsMissingAuthorizationWhenSiblingsAreSecured() {
        String oldCtrl = """
                import org.springframework.security.access.prepost.PreAuthorize;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class OrderController {
                    @GetMapping("/{id}")
                    @PreAuthorize("hasRole('USER')")
                    public String get(@PathVariable String id) { return id; }
                }
                """;
        String newCtrl = """
                import org.springframework.security.access.prepost.PreAuthorize;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class OrderController {
                    @GetMapping("/{id}")
                    @PreAuthorize("hasRole('USER')")
                    public String get(@PathVariable String id) { return id; }

                    @GetMapping("/export-all")
                    public String exportAll() { return "all"; }
                }
                """;

        Tier1AuditReport report = engine.evaluate("main", "head", List.of(
                new DiffFileChunk("src/main/java/com/example/OrderController.java", ChangeType.MODIFIED, oldCtrl, newCtrl)
        ));

        assertThat(report.findings())
                .hasSize(1)
                .allMatch(f -> f.ruleId().equals("AT003") && f.severity() == RiskSeverity.CRITICAL);
    }

    @Test
    void detectsUnusedRequestParamInNewEndpointAndAllowsUsedInputs() {
        String oldCtrl = """
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class InventoryController {
                    @GetMapping("/health")
                    public String health() { return "ok"; }
                }
                """;
        String badCtrl = """
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class InventoryController {
                    @GetMapping("/health")
                    public String health() { return "ok"; }

                    @GetMapping("/items/{warehouseId}")
                    public String searchItems(@PathVariable String warehouseId,
                                              @RequestParam String category) {
                        return "all-items";
                    }
                }
                """;
        String cleanCtrl = """
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class InventoryController {
                    @GetMapping("/health")
                    public String health() { return "ok"; }

                    @GetMapping("/items/{warehouseId}")
                    public String searchItems(@PathVariable String warehouseId,
                                              @RequestParam String category) {
                        return "items:" + category;
                    }
                }
                """;

        Tier1AuditReport badReport = engine.evaluate("main", "head", List.of(
                new DiffFileChunk("src/main/java/com/example/InventoryController.java", ChangeType.MODIFIED, oldCtrl, badCtrl)
        ));
        assertThat(badReport.findings())
                .hasSize(1)
                .allMatch(f -> f.ruleId().equals("AT002") && f.message().contains("category"));

        Tier1AuditReport cleanReport = engine.evaluate("main", "head", List.of(
                new DiffFileChunk("src/main/java/com/example/InventoryController.java", ChangeType.MODIFIED, oldCtrl, cleanCtrl)
        ));
        assertThat(cleanReport.findings()).isEmpty();
    }
}
