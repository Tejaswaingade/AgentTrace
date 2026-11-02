package com.agenttrace.repository;

import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA Repository for {@link AuditRiskFinding}.
 */
@Repository
public interface AuditRiskFindingRepository extends JpaRepository<AuditRiskFinding, UUID>, JpaSpecificationExecutor<AuditRiskFinding> {

    /**
     * Find all risk findings for a given audit record ID.
     *
     * @param auditRecordId UUID of the audit record
     * @return List of matching risk findings
     */
    List<AuditRiskFinding> findByAuditRecordId(UUID auditRecordId);

    /**
     * Find all risk findings matching a given severity level.
     *
     * @param severity Severity enum
     * @return List of matching risk findings
     */
    List<AuditRiskFinding> findBySeverity(RiskSeverity severity);

    /**
     * Find all risk findings matching a given risk category.
     *
     * @param category RiskCategory enum
     * @return List of matching risk findings
     */
    List<AuditRiskFinding> findByCategory(RiskCategory category);

    /**
     * Find all risk findings for an audit record filtered by severity.
     *
     * @param auditRecordId UUID of the audit record
     * @param severity      Severity enum
     * @return List of matching risk findings
     */
    List<AuditRiskFinding> findByAuditRecordIdAndSeverity(UUID auditRecordId, RiskSeverity severity);
}

