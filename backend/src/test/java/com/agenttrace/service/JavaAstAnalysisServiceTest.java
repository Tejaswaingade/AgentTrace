package com.agenttrace.service;

import com.agenttrace.dto.AstAnalysisResult;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@DisplayName("JavaAstAnalysisService AST Blast-Radius Tests")
class JavaAstAnalysisServiceTest {

    private JavaAstAnalysisService astAnalysisService;
    private AuditRecord mockAuditRecord;

    @BeforeEach
    void setUp() {
        astAnalysisService = new JavaAstAnalysisService();
        mockAuditRecord = AuditRecord.builder()
                .id(UUID.randomUUID())
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(42)
                .prTitle("Refactor payment processing")
                .commitSha("abc1234567890def")
                .status(AuditStatus.ANALYZING)
                .build();
    }

    @Test
    @DisplayName("Should detect and flag stripping @Transactional annotation from a method as high risk")
    void shouldDetectStrippedTransactionalAnnotation() {
        String oldCode = """
            package com.agenttrace.payment;
            
            import org.springframework.transaction.annotation.Transactional;
            
            public class PaymentService {
            
                @Transactional
                public void processRefund(String paymentId, double amount) {
                    executeRefund(paymentId, amount);
                }
            }
            """;

        String newCode = """
            package com.agenttrace.payment;
            
            public class PaymentService {
            
                public void processRefund(String paymentId, double amount) {
                    executeRefund(paymentId, amount);
                }
            }
            """;

        DiffFileChunk chunk = DiffFileChunk.builder()
                .filePath("src/main/java/com/agenttrace/payment/PaymentService.java")
                .changeType(ChangeType.MODIFIED)
                .oldContentDelta(oldCode)
                .newContentDelta(newCode)
                .build();

        ClassModificationRecord record = astAnalysisService.analyzeJavaChunk(chunk, mockAuditRecord);

        assertThat(record).isNotNull();
        assertThat(record.getClassName()).isEqualTo("PaymentService");
        assertThat(record.getPackageName()).isEqualTo("com.agenttrace.payment");
        assertThat(record.getDroppedAnnotations()).contains("@Transactional");
        assertThat(record.getModifiedMethods()).contains("processRefund(String,double)");
    }

    @Test
    @DisplayName("Should accurately count removed null checks (Objects.requireNonNull, if == null)")
    void shouldAccuratelyCountRemovedNullChecks() {
        String oldCode = """
            package com.agenttrace.order;
            
            import java.util.Objects;
            
            public class OrderValidator {
            
                public void validateOrder(String orderId, String customerId) {
                    Objects.requireNonNull(orderId, "orderId cannot be null");
                    if (customerId == null) {
                        throw new IllegalArgumentException("customerId required");
                    }
                    if (null == orderId) {
                        return;
                    }
                }
            }
            """;

        String newCode = """
            package com.agenttrace.order;
            
            public class OrderValidator {
            
                public void validateOrder(String orderId, String customerId) {
                    // checks removed for performance
                }
            }
            """;

        DiffFileChunk chunk = DiffFileChunk.builder()
                .filePath("src/main/java/com/agenttrace/order/OrderValidator.java")
                .changeType(ChangeType.MODIFIED)
                .oldContentDelta(oldCode)
                .newContentDelta(newCode)
                .build();

        ClassModificationRecord record = astAnalysisService.analyzeJavaChunk(chunk, mockAuditRecord);

        // 1 Objects.requireNonNull + 2 if (null) checks = 3 dropped checks
        assertThat(record.getDroppedNullChecksCount()).isEqualTo(3);
        assertThat(record.getModifiedMethods()).contains("validateOrder(String,String)");
    }

    @Test
    @DisplayName("Should handle syntax errors and incomplete diff snippets safely without crashing")
    void shouldHandleSyntaxErrorsAndIncompleteDiffSafely() {
        // Broken syntax / truncated hunk snippet
        String brokenOldCode = """
            @@ -45,7 +45,6 @@
            -    @PreAuthorize("hasRole('ADMIN')")
            -    Objects.requireNonNull(badSyntax {[[
            """;

        String brokenNewCode = """
            +    // removed auth and checks
            +    incomplete syntax ;;;; {{{
            """;

        DiffFileChunk chunk = DiffFileChunk.builder()
                .filePath("src/main/java/com/agenttrace/admin/AdminService.java")
                .changeType(ChangeType.MODIFIED)
                .oldContentDelta(brokenOldCode)
                .newContentDelta(brokenNewCode)
                .build();

        // Must not throw any exception
        ClassModificationRecord record = assertDoesNotThrow(() ->
                astAnalysisService.analyzeJavaChunk(chunk, mockAuditRecord)
        );

        assertThat(record).isNotNull();
        assertThat(record.getFilePath()).isEqualTo("src/main/java/com/agenttrace/admin/AdminService.java");
        assertThat(record.getClassName()).isEqualTo("AdminService");
        // Fallback should still detect @PreAuthorize dropped
        assertThat(record.getDroppedAnnotations()).contains("@PreAuthorize");
        // Fallback should still detect Objects.requireNonNull dropped
        assertThat(record.getDroppedNullChecksCount()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should calculate total flagged risks in AstAnalysisResult across multiple Java files")
    void shouldCalculateTotalFlaggedRisksAcrossFiles() {
        String codeWithDroppedAnnOld = """
            package com.agenttrace.auth;
            import org.springframework.security.access.prepost.PreAuthorize;
            public class AuthService {
                @PreAuthorize("hasRole('USER')")
                public void login() {}
            }
            """;
        String codeWithDroppedAnnNew = """
            package com.agenttrace.auth;
            public class AuthService {
                public void login() {}
            }
            """;

        String codeWithDroppedNullOld = """
            package com.agenttrace.util;
            import java.util.Objects;
            public class StringUtil {
                public static String clean(String s) {
                    Objects.requireNonNull(s);
                    return s.trim();
                }
            }
            """;
        String codeWithDroppedNullNew = """
            package com.agenttrace.util;
            public class StringUtil {
                public static String clean(String s) {
                    return s.trim();
                }
            }
            """;

        DiffFileChunk chunk1 = DiffFileChunk.builder()
                .filePath("src/main/java/com/agenttrace/auth/AuthService.java")
                .changeType(ChangeType.MODIFIED)
                .oldContentDelta(codeWithDroppedAnnOld)
                .newContentDelta(codeWithDroppedAnnNew)
                .build();

        DiffFileChunk chunk2 = DiffFileChunk.builder()
                .filePath("src/main/java/com/agenttrace/util/StringUtil.java")
                .changeType(ChangeType.MODIFIED)
                .oldContentDelta(codeWithDroppedNullOld)
                .newContentDelta(codeWithDroppedNullNew)
                .build();

        AstAnalysisResult result = astAnalysisService.analyzeDiffChunks(List.of(chunk1, chunk2), mockAuditRecord);

        assertThat(result.modifications()).hasSize(2);
        // 1 dropped annotation + 1 dropped null check = 2 flagged risks
        assertThat(result.totalFlaggedRisks()).isEqualTo(2);
        assertThat(result.summary()).contains("Analyzed 2 Java files");
    }
}

