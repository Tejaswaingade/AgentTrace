package com.agenttrace.repository;

import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA Repository for {@link AuditRiskFinding}.
 */
@Repository
public interface AuditRiskFindingRepository extends JpaRepository<AuditRiskFinding, UUID>, JpaSpecificationExecutor<AuditRiskFinding> {

    List<AuditRiskFinding> findByAuditRecordId(UUID auditRecordId);

    List<AuditRiskFinding> findByAuditRecordIdAndStatus(UUID auditRecordId, FindingStatus status);

    List<AuditRiskFinding> findBySeverity(RiskSeverity severity);

    List<AuditRiskFinding> findByCategory(RiskCategory category);

    List<AuditRiskFinding> findByAuditRecordIdAndSeverity(UUID auditRecordId, RiskSeverity severity);

    @Query("SELECT f FROM AuditRiskFinding f JOIN FETCH f.auditRecord r WHERE f.status = :status ORDER BY f.acceptedAt DESC")
    List<AuditRiskFinding> findAllByStatusWithAuditOrderByAcceptedAtDesc(@Param("status") FindingStatus status);

    @Query("SELECT f FROM AuditRiskFinding f JOIN FETCH f.auditRecord r WHERE f.status = :status AND LOWER(r.repositoryName) = LOWER(:repo) ORDER BY f.acceptedAt DESC")
    List<AuditRiskFinding> findByRepositoryAndStatusWithAuditOrderByAcceptedAtDesc(@Param("repo") String repo,
                                                                                 @Param("status") FindingStatus status);
}
