package com.agenttrace.repository;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA Repository for {@link AuditRecord}.
 */
@Repository
public interface AuditRecordRepository extends JpaRepository<AuditRecord, UUID>, JpaSpecificationExecutor<AuditRecord> {

    /**
     * Find all audit records for a repository and pull request number.
     *
     * @param repositoryName    Repository name (e.g. "owner/repo")
     * @param pullRequestNumber Pull request number
     * @return List of matching audit records
     */
    List<AuditRecord> findByRepositoryNameAndPullRequestNumber(String repositoryName, Integer pullRequestNumber);

    /**
     * Find the most recent audit record for a given repository and pull request.
     *
     * @param repositoryName    Repository name (e.g. "owner/repo")
     * @param pullRequestNumber Pull request number
     * @return Optional containing the latest record if present
     */
    Optional<AuditRecord> findTopByRepositoryNameAndPullRequestNumberOrderByCreatedAtDesc(String repositoryName, Integer pullRequestNumber);

    /**
     * Find all audit records for a repository ordered by creation date descending.
     *
     * @param repositoryName Repository name (e.g. "owner/repo")
     * @return List of matching audit records
     */
    List<AuditRecord> findByRepositoryNameOrderByCreatedAtDesc(String repositoryName);

    /**
     * Find all audit records currently in the specified status.
     *
     * @param status The audit status
     * @return List of matching audit records
     */
    List<AuditRecord> findByStatus(AuditStatus status);

    /**
     * Find audit record by commit SHA.
     *
     * @param commitSha The commit SHA string
     * @return Optional containing the matching record
     */
    Optional<AuditRecord> findByCommitSha(String commitSha);

    /**
     * Count total unique repositories audited by AgentTrace.
     *
     * @return Count of distinct repository names
     */
    @Query("SELECT COUNT(DISTINCT a.repositoryName) FROM AuditRecord a")
    long countDistinctRepositories();
}
