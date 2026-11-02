package com.agenttrace.dto;

import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO representing class structural modifications detected by JavaParser AST analysis.
 */
@Builder
public record ClassModificationDto(
        UUID id,
        String className,
        String packageName,
        String filePath,
        ChangeType changeType,
        List<String> modifiedMethods,
        List<String> droppedAnnotations,
        int droppedNullChecksCount,
        Instant createdAt
) {
    public static ClassModificationDto fromEntity(ClassModificationRecord entity) {
        if (entity == null) {
            return null;
        }
        return ClassModificationDto.builder()
                .id(entity.getId())
                .className(entity.getClassName())
                .packageName(entity.getPackageName())
                .filePath(entity.getFilePath())
                .changeType(entity.getChangeType())
                .modifiedMethods(entity.getModifiedMethods())
                .droppedAnnotations(entity.getDroppedAnnotations())
                .droppedNullChecksCount(entity.getDroppedNullChecksCount())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

