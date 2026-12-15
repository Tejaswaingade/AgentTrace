package com.agenttrace.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Entity representing an audit record for a GitHub Pull Request blast radius & integrity audit.
 */
@Entity
@Table(name = "audit_records", indexes = {
    @Index(name = "idx_repo_pr", columnList = "repository_name, pull_request_number"),
    @Index(name = "idx_commit_sha", columnList = "commit_sha"),
    @Index(name = "idx_status", columnList = "status")
})
@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    @EqualsAndHashCode.Include
    private UUID id;

    @NotNull
    @Column(name = "repository_name", nullable = false)
    private String repositoryName;

    @NotNull
    @Column(name = "pull_request_number", nullable = false)
    private Integer pullRequestNumber;

    @NotNull
    @Column(name = "pr_title", nullable = false, length = 1000)
    private String prTitle;

    @Lob
    @Column(name = "pr_description", columnDefinition = "TEXT")
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    private String prDescription;

    @NotNull
    @Column(name = "commit_sha", nullable = false, length = 64)
    private String commitSha;

    @Min(0)
    @Max(100)
    @Column(name = "intent_match_score")
    private Integer intentMatchScore;

    @Lob
    @Column(name = "audit_summary", columnDefinition = "TEXT")
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    private String auditSummary;

    @Column(name = "intent_check_available")
    private Boolean intentCheckAvailable;

    @Lob
    @Column(name = "requirements_checklist", columnDefinition = "TEXT")
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    private String requirementsChecklist;

    @Builder.Default
    @NotNull
    @Column(name = "flagged_risks_count", nullable = false)
    private Integer flaggedRisksCount = 0;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AuditStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @jakarta.persistence.OneToMany(mappedBy = "auditRecord", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true, fetch = jakarta.persistence.FetchType.LAZY)
    @Builder.Default
    @ToString.Exclude
    private java.util.List<ClassModificationRecord> classModifications = new java.util.ArrayList<>();

    @jakarta.persistence.OneToMany(mappedBy = "auditRecord", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true, fetch = jakarta.persistence.FetchType.LAZY)
    @Builder.Default
    @ToString.Exclude
    private java.util.List<AuditRiskFinding> riskFindings = new java.util.ArrayList<>();

    public void addClassModification(ClassModificationRecord modification) {
        if (classModifications == null) {
            classModifications = new java.util.ArrayList<>();
        }
        classModifications.add(modification);
        modification.setAuditRecord(this);
    }

    public void addRiskFinding(AuditRiskFinding finding) {
        if (riskFindings == null) {
            riskFindings = new java.util.ArrayList<>();
        }
        riskFindings.add(finding);
        finding.setAuditRecord(this);
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (flaggedRisksCount == null) {
            flaggedRisksCount = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
