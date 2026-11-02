package com.agenttrace.controller;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("AuditRecordController REST API Tests")
class AuditRecordControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditRecordRepository auditRecordRepository;

    @Autowired
    private ClassModificationRepository classModificationRepository;

    @Autowired
    private AuditRiskFindingRepository auditRiskFindingRepository;

    @BeforeEach
    void cleanUp() {
        auditRiskFindingRepository.deleteAll();
        classModificationRepository.deleteAll();
        auditRecordRepository.deleteAll();
    }

    @Test
    @DisplayName("GET /api/audits should return paginated list of audit records")
    void shouldReturnPaginatedAuditRecords() throws Exception {
        AuditRecord record1 = AuditRecord.builder()
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(10)
                .prTitle("feat: add feature 10")
                .commitSha("sha-10")
                .status(AuditStatus.COMPLETED)
                .intentMatchScore(95)
                .build();
        auditRecordRepository.save(record1);

        AuditRecord record2 = AuditRecord.builder()
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(11)
                .prTitle("feat: add feature 11")
                .commitSha("sha-11")
                .status(AuditStatus.ANALYZING)
                .build();
        auditRecordRepository.save(record2);

        mockMvc.perform(get("/api/audits")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[0].repositoryName", is("agenttrace-org/agenttrace-core")));
    }

    @Test
    @DisplayName("GET /api/audits/{id} should return detailed audit record with modifications and risk findings")
    void shouldReturnAuditRecordDetailsById() throws Exception {
        AuditRecord record = AuditRecord.builder()
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(25)
                .prTitle("refactor: update payments")
                .prDescription("Refactor payment gateway methods")
                .commitSha("sha-25")
                .status(AuditStatus.COMPLETED)
                .intentMatchScore(78)
                .auditSummary("• Moderate blast radius.")
                .flaggedRisksCount(1)
                .build();
        record = auditRecordRepository.save(record);

        ClassModificationRecord mod = ClassModificationRecord.builder()
                .auditRecord(record)
                .className("PaymentProcessor")
                .packageName("com.agenttrace.payment")
                .filePath("src/main/java/PaymentProcessor.java")
                .changeType(ChangeType.MODIFIED)
                .modifiedMethods(List.of("public void processPayment(BigDecimal)"))
                .droppedAnnotations(List.of("@Transactional"))
                .droppedNullChecksCount(1)
                .build();
        classModificationRepository.save(mod);

        AuditRiskFinding finding = AuditRiskFinding.builder()
                .auditRecord(record)
                .severity(RiskSeverity.CRITICAL)
                .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                .filePath("src/main/java/PaymentProcessor.java")
                .lineNumber(45)
                .description("Dropped @Transactional from public method")
                .codeSnippet("- @Transactional")
                .build();
        auditRiskFindingRepository.save(finding);

        mockMvc.perform(get("/api/audits/" + record.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(record.getId().toString())))
                .andExpect(jsonPath("$.repositoryName", is("agenttrace-org/agenttrace-core")))
                .andExpect(jsonPath("$.pullRequestNumber", is(25)))
                .andExpect(jsonPath("$.prTitle", is("refactor: update payments")))
                .andExpect(jsonPath("$.intentMatchScore", is(78)))
                .andExpect(jsonPath("$.classModifications", hasSize(1)))
                .andExpect(jsonPath("$.classModifications[0].className", is("PaymentProcessor")))
                .andExpect(jsonPath("$.classModifications[0].droppedAnnotations[0]", is("@Transactional")))
                .andExpect(jsonPath("$.riskFindings", hasSize(1)))
                .andExpect(jsonPath("$.riskFindings[0].severity", is("CRITICAL")))
                .andExpect(jsonPath("$.riskFindings[0].category", is("ARCHITECTURAL_VIOLATION")));
    }

    @Test
    @DisplayName("GET /api/audits/{id} should return 404 Not Found when ID does not exist")
    void shouldReturn404WhenAuditRecordNotFound() throws Exception {
        UUID nonExistentId = UUID.randomUUID();

        mockMvc.perform(get("/api/audits/" + nonExistentId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/audits/repo/{owner}/{repo} should return audits filtered by owner/repo")
    void shouldReturnAuditsByOwnerAndRepo() throws Exception {
        AuditRecord record = AuditRecord.builder()
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(30)
                .prTitle("feat: repo filter test")
                .commitSha("sha-30")
                .status(AuditStatus.COMPLETED)
                .build();
        auditRecordRepository.save(record);

        AuditRecord otherRecord = AuditRecord.builder()
                .repositoryName("other-org/other-repo")
                .pullRequestNumber(99)
                .prTitle("other PR")
                .commitSha("sha-99")
                .status(AuditStatus.COMPLETED)
                .build();
        auditRecordRepository.save(otherRecord);

        mockMvc.perform(get("/api/audits/repo/agenttrace-org/agenttrace-core")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].repositoryName", is("agenttrace-org/agenttrace-core")))
                .andExpect(jsonPath("$[0].pullRequestNumber", is(30)));
    }

    @Test
    @DisplayName("GET /api/audits/repo?name=owner/repo should return audits filtered via query param")
    void shouldReturnAuditsByQueryParam() throws Exception {
        AuditRecord record = AuditRecord.builder()
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(31)
                .prTitle("feat: query param test")
                .commitSha("sha-31")
                .status(AuditStatus.COMPLETED)
                .build();
        auditRecordRepository.save(record);

        mockMvc.perform(get("/api/audits/repo")
                        .param("name", "agenttrace-org/agenttrace-core")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].pullRequestNumber", is(31)));
    }
}

