package com.agenttrace.service;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("PrAuditOrchestrationService Integration Tests")
class PrAuditOrchestrationServiceTest {

    @Autowired
    private PrAuditOrchestrationService orchestrationService;

    @Autowired
    private AuditRecordRepository auditRecordRepository;

    @Autowired
    private ClassModificationRepository classModificationRepository;

    @Autowired
    private AuditRiskFindingRepository auditRiskFindingRepository;

    @MockBean
    private GitHubDiffService diffService;

    @BeforeEach
    void cleanUp() {
        auditRiskFindingRepository.deleteAll();
        classModificationRepository.deleteAll();
        auditRecordRepository.deleteAll();
    }

    @Test
    @DisplayName("Should orchestrate PR audit end-to-end: fetch diff, analyze AST, persist ClassModificationRecord, update status")
    void shouldOrchestratePrAuditSuccessfully() throws Exception {
        AuditRecord auditRecord = AuditRecord.builder()
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(77)
                .prTitle("feat: optimize order processing")
                .commitSha("commit-sha-77")
                .status(AuditStatus.PENDING)
                .flaggedRisksCount(0)
                .build();
        auditRecord = auditRecordRepository.save(auditRecord);

        String sampleDiff = """
            diff --git a/src/main/java/com/agenttrace/OrderService.java b/src/main/java/com/agenttrace/OrderService.java
            index 1234567..89abcdef 100644
            --- a/src/main/java/com/agenttrace/OrderService.java
            +++ b/src/main/java/com/agenttrace/OrderService.java
            @@ -10,7 +10,6 @@ public class OrderService {
                 private String status;
            -    @Transactional
                 public void cancelOrder(String id) {
            -        Objects.requireNonNull(id);
            +        log.info("Canceling without check");
                 }
             }
            """;

        when(diffService.fetchPrDiff(anyString(), anyInt(), isNull())).thenReturn(sampleDiff);
        when(diffService.parseDiff(sampleDiff)).thenCallRealMethod();

        CompletableFuture<Void> future = orchestrationService.orchestrateAudit(
                auditRecord.getId(), "agenttrace-org/agenttrace-core", 77);
        future.get(); // Wait for completion

        // Verify AuditRecord updated
        AuditRecord updatedRecord = auditRecordRepository.findById(auditRecord.getId()).orElseThrow();
        assertThat(updatedRecord.getStatus()).isEqualTo(AuditStatus.COMPLETED);
        assertThat(updatedRecord.getIntentMatchScore()).isNotNull();
        assertThat(updatedRecord.getFlaggedRisksCount()).isGreaterThanOrEqualTo(2); // 1 dropped annotation + 1 dropped null check
        assertThat(updatedRecord.getAuditSummary()).isNotEmpty();

        // Verify ClassModificationRecord persisted
        List<ClassModificationRecord> modifications = classModificationRepository.findByAuditRecordId(auditRecord.getId());
        assertThat(modifications).hasSize(1);

        ClassModificationRecord mod = modifications.get(0);
        assertThat(mod.getClassName()).isEqualTo("OrderService");
        assertThat(mod.getDroppedAnnotations()).contains("@Transactional");
        assertThat(mod.getDroppedNullChecksCount()).isEqualTo(1);

        // Verify AuditRiskFinding persisted
        List<AuditRiskFinding> findings = auditRiskFindingRepository.findByAuditRecordId(auditRecord.getId());
        assertThat(findings).isNotEmpty();
    }
}

