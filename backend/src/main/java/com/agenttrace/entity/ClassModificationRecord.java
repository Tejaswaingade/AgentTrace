package com.agenttrace.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entity representing an AST-analyzed class modification within a Pull Request.
 */
@Entity
@Table(name = "class_modification_records", indexes = {
    @Index(name = "idx_cmr_audit_record", columnList = "audit_record_id"),
    @Index(name = "idx_cmr_file_path", columnList = "file_path"),
    @Index(name = "idx_cmr_class_name", columnList = "class_name")
})
@Getter
@Setter
@ToString(exclude = "auditRecord")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClassModificationRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    @EqualsAndHashCode.Include
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "audit_record_id", nullable = false)
    private AuditRecord auditRecord;

    @Column(name = "class_name")
    private String className;

    @Column(name = "package_name")
    private String packageName;

    @NotNull
    @Column(name = "file_path", nullable = false, length = 1000)
    private String filePath;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "change_type", nullable = false, length = 32)
    private ChangeType changeType;

    @Builder.Default
    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "modified_methods", columnDefinition = "TEXT")
    private List<String> modifiedMethods = new ArrayList<>();

    @Builder.Default
    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "dropped_annotations", columnDefinition = "TEXT")
    private List<String> droppedAnnotations = new ArrayList<>();

    @Builder.Default
    @Column(name = "dropped_null_checks_count", nullable = false)
    private int droppedNullChecksCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (modifiedMethods == null) {
            modifiedMethods = new ArrayList<>();
        }
        if (droppedAnnotations == null) {
            droppedAnnotations = new ArrayList<>();
        }
    }
}

