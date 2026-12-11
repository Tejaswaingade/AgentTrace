package com.agenttrace.service;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.entity.RiskSeverity;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Processes inline PR comment suppressions ({@code /agenttrace accept <RULE_ID> reason: <text>})
 * after verifying repository write/admin permissions through GitHub's collaborator API.
 */
@Service
public class SuppressionService {

    private static final Logger log = LoggerFactory.getLogger(SuppressionService.class);
    private static final Pattern ACCEPT_PATTERN = Pattern.compile(
            "(?im)^\\s*/agenttrace\\s+accept\\s+([A-Za-z0-9_-]+)\\s+reason:\\s*(.+?)\\s*$");

    private final GitHubPermissionService permissionService;
    private final AuditRecordRepository auditRecordRepository;
    private final AuditRiskFindingRepository auditRiskFindingRepository;
    private final ClassModificationRepository classModificationRepository;
    private final GitHubPrCommentService githubPrCommentService;

    public SuppressionService(
            GitHubPermissionService permissionService,
            AuditRecordRepository auditRecordRepository,
            AuditRiskFindingRepository auditRiskFindingRepository,
            ClassModificationRepository classModificationRepository,
            GitHubPrCommentService githubPrCommentService) {
        this.permissionService = permissionService;
        this.auditRecordRepository = auditRecordRepository;
        this.auditRiskFindingRepository = auditRiskFindingRepository;
        this.classModificationRepository = classModificationRepository;
        this.githubPrCommentService = githubPrCommentService;
    }

    public record AcceptCommand(String ruleId, String reason) {}

    public enum Outcome {
        ACCEPTED,
        FORBIDDEN,
        NOT_FOUND,
        IGNORED
    }

    public record SuppressionResult(
            Outcome outcome,
            String ruleId,
            int acceptedCount,
            int remainingOpenRisks,
            String approver,
            String message
    ) {}

    public Optional<AcceptCommand> parseAcceptCommand(String commentBody) {
        if (commentBody == null || commentBody.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = ACCEPT_PATTERN.matcher(commentBody);
        if (!matcher.find()) {
            return Optional.empty();
        }
        String ruleId = matcher.group(1).trim().toUpperCase();
        String reason = matcher.group(2).trim();
        if (ruleId.isEmpty() || reason.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new AcceptCommand(ruleId, reason));
    }

    /**
     * Evaluates a PR comment and accepts matching findings if {@code authenticatedSenderLogin}
     * holds write or admin permission on {@code repositoryName}.
     */
    @Transactional
    public SuppressionResult processAcceptComment(
            String repositoryName,
            int pullRequestNumber,
            String commentBody,
            String authenticatedSenderLogin) {

        Optional<AcceptCommand> parsed = parseAcceptCommand(commentBody);
        if (parsed.isEmpty()) {
            return new SuppressionResult(Outcome.IGNORED, null, 0, 0, authenticatedSenderLogin,
                    "Comment does not contain a valid '/agenttrace accept <RULE_ID> reason: <text>' command.");
        }

        AcceptCommand command = parsed.get();
        if (authenticatedSenderLogin == null || authenticatedSenderLogin.isBlank()
                || !permissionService.hasWriteOrAdminPermission(repositoryName, authenticatedSenderLogin)) {
            log.warn("Rejected /agenttrace accept {} by '{}' on {} PR #{}: insufficient permission",
                    command.ruleId(), authenticatedSenderLogin, repositoryName, pullRequestNumber);
            return new SuppressionResult(Outcome.FORBIDDEN, command.ruleId(), 0, 0, authenticatedSenderLogin,
                    "Only users with write or admin permission on " + repositoryName + " may accept AgentTrace findings.");
        }

        Optional<AuditRecord> auditOpt = auditRecordRepository
                .findTopByRepositoryNameAndPullRequestNumberOrderByCreatedAtDesc(repositoryName, pullRequestNumber);
        if (auditOpt.isEmpty()) {
            return new SuppressionResult(Outcome.NOT_FOUND, command.ruleId(), 0, 0, authenticatedSenderLogin,
                    "No audit record found for " + repositoryName + " PR #" + pullRequestNumber);
        }

        AuditRecord auditRecord = auditOpt.get();
        List<AuditRiskFinding> findings = auditRiskFindingRepository.findByAuditRecordId(auditRecord.getId());
        Instant now = Instant.now();
        int newlyAccepted = 0;

        for (AuditRiskFinding finding : findings) {
            if (finding.getStatus() != FindingStatus.ACCEPTED
                    && command.ruleId().equalsIgnoreCase(finding.getRuleId())) {
                finding.setStatus(FindingStatus.ACCEPTED);
                finding.setAcceptedBy(authenticatedSenderLogin);
                finding.setAcceptedAt(now);
                finding.setAcceptanceReason(command.reason());
                auditRiskFindingRepository.save(finding);
                newlyAccepted++;
            }
        }

        int openRisks = (int) findings.stream()
                .filter(f -> f.getStatus() != FindingStatus.ACCEPTED)
                .filter(f -> f.getSeverity() == RiskSeverity.CRITICAL || f.getSeverity() == RiskSeverity.WARNING)
                .count();

        boolean allAccepted = !findings.isEmpty() && findings.stream()
                .allMatch(f -> f.getStatus() == FindingStatus.ACCEPTED);

        auditRecord.setFlaggedRisksCount(openRisks);
        if (allAccepted && (auditRecord.getIntentMatchScore() == null || auditRecord.getIntentMatchScore() < 90)) {
            auditRecord.setIntentMatchScore(95);
        }
        auditRecordRepository.save(auditRecord);

        try {
            List<ClassModificationRecord> mods = classModificationRepository.findByAuditRecordId(auditRecord.getId());
            githubPrCommentService.postOrUpdateReviewComment(
                    repositoryName, pullRequestNumber, auditRecord, findings, mods);
        } catch (Exception ex) {
            log.warn("Failed to refresh GitHub PR comment after accepting {} on {} PR #{}: {}",
                    command.ruleId(), repositoryName, pullRequestNumber, ex.getMessage());
        }

        String msg = String.format("Accepted %d finding(s) for rule %s by @%s (%d open risks remaining).",
                newlyAccepted, command.ruleId(), authenticatedSenderLogin, openRisks);
        log.info("{} [{} PR #{}]", msg, repositoryName, pullRequestNumber);
        return new SuppressionResult(Outcome.ACCEPTED, command.ruleId(), newlyAccepted, openRisks, authenticatedSenderLogin, msg);
    }
}
