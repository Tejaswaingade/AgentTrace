package com.agenttrace.controller;

import com.agenttrace.dto.AcceptedApprovalDto;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.repository.AuditRiskFindingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST Controller exposing accepted risk approvals across audited repositories.
 */
@RestController
@RequestMapping("/api/approvals")
@RequiredArgsConstructor
public class ApprovalsController {

    private final AuditRiskFindingRepository auditRiskFindingRepository;

    @GetMapping
    public ResponseEntity<List<AcceptedApprovalDto>> getAcceptedApprovals(
            @RequestParam(required = false) String repo) {
        List<AuditRiskFinding> findings = (repo != null && !repo.isBlank())
                ? auditRiskFindingRepository.findByRepositoryAndStatusWithAuditOrderByAcceptedAtDesc(
                        repo.trim(), FindingStatus.ACCEPTED)
                : auditRiskFindingRepository.findAllByStatusWithAuditOrderByAcceptedAtDesc(FindingStatus.ACCEPTED);

        List<AcceptedApprovalDto> response = findings.stream()
                .map(AcceptedApprovalDto::fromEntity)
                .toList();
        return ResponseEntity.ok(response);
    }
}
