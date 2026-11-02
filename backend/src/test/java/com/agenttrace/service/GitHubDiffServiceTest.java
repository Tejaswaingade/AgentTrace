package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.entity.ChangeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GitHubDiffService Unified Diff Parsing Tests")
class GitHubDiffServiceTest {

    private GitHubDiffService diffService;

    @BeforeEach
    void setUp() {
        AgentTraceProperties properties = new AgentTraceProperties();
        properties.getGithub().setToken("dummy-token");
        diffService = new GitHubDiffService(properties);
    }

    @Test
    @DisplayName("Should accurately parse multi-file unified git diff containing ADDED, MODIFIED, and DELETED files")
    void shouldParseMultiFileUnifiedDiffAccurately() {
        String sampleDiff = """
            diff --git a/src/main/java/com/agenttrace/OrderService.java b/src/main/java/com/agenttrace/OrderService.java
            index 1234567..89abcdef 100644
            --- a/src/main/java/com/agenttrace/OrderService.java
            +++ b/src/main/java/com/agenttrace/OrderService.java
            @@ -10,7 +10,6 @@ public class OrderService {
                 private String status;
            -    @Transactional
                 public void cancel() {
            +        log.info("Canceling");
                 }
             }
            diff --git a/src/main/java/com/agenttrace/NewComponent.java b/src/main/java/com/agenttrace/NewComponent.java
            new file mode 100644
            index 0000000..abcdef1
            --- /dev/null
            +++ b/src/main/java/com/agenttrace/NewComponent.java
            @@ -0,0 +1,5 @@
            +package com.agenttrace;
            +public class NewComponent {
            +}
            diff --git a/src/main/java/com/agenttrace/OldLegacy.java b/src/main/java/com/agenttrace/OldLegacy.java
            deleted file mode 100644
            index abcdef1..0000000
            --- a/src/main/java/com/agenttrace/OldLegacy.java
            +++ /dev/null
            @@ -1,5 +0,0 @@
            -package com.agenttrace;
            -public class OldLegacy {}
            """;

        List<DiffFileChunk> chunks = diffService.parseDiff(sampleDiff);

        assertThat(chunks).hasSize(3);

        // 1. Modified file
        DiffFileChunk modified = chunks.get(0);
        assertThat(modified.filePath()).isEqualTo("src/main/java/com/agenttrace/OrderService.java");
        assertThat(modified.changeType()).isEqualTo(ChangeType.MODIFIED);
        assertThat(modified.isJavaFile()).isTrue();
        assertThat(modified.oldContentDelta()).contains("@Transactional");
        assertThat(modified.newContentDelta()).doesNotContain("@Transactional");
        assertThat(modified.newContentDelta()).contains("log.info(\"Canceling\")");

        // 2. Added file
        DiffFileChunk added = chunks.get(1);
        assertThat(added.filePath()).isEqualTo("src/main/java/com/agenttrace/NewComponent.java");
        assertThat(added.changeType()).isEqualTo(ChangeType.ADDED);
        assertThat(added.oldContentDelta()).isEmpty();
        assertThat(added.newContentDelta()).contains("public class NewComponent");

        // 3. Deleted file
        DiffFileChunk deleted = chunks.get(2);
        assertThat(deleted.filePath()).isEqualTo("src/main/java/com/agenttrace/OldLegacy.java");
        assertThat(deleted.changeType()).isEqualTo(ChangeType.DELETED);
        assertThat(deleted.oldContentDelta()).contains("public class OldLegacy");
        assertThat(deleted.newContentDelta()).isEmpty();
    }

    @Test
    @DisplayName("Should return empty list when diff is null or blank")
    void shouldReturnEmptyListForBlankDiff() {
        assertThat(diffService.parseDiff(null)).isEmpty();
        assertThat(diffService.parseDiff("")).isEmpty();
        assertThat(diffService.parseDiff("   ")).isEmpty();
    }
}

