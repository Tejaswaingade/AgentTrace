package com.agenttrace.repository;

import com.agenttrace.entity.ClassModificationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data JPA Repository for {@link ClassModificationRecord}.
 */
@Repository
public interface ClassModificationRepository extends JpaRepository<ClassModificationRecord, UUID>, JpaSpecificationExecutor<ClassModificationRecord> {

    /**
     * Find all class modification records associated with an audit record ID.
     *
     * @param auditRecordId The UUID of the audit record
     * @return List of matching class modification records
     */
    List<ClassModificationRecord> findByAuditRecordId(UUID auditRecordId);

    /**
     * Find all class modification records matching a given file path.
     *
     * @param filePath The repository-relative file path
     * @return List of matching class modification records
     */
    List<ClassModificationRecord> findByFilePath(String filePath);

    /**
     * Find all class modification records matching a class name.
     *
     * @param className The simple class name
     * @return List of matching class modification records
     */
    List<ClassModificationRecord> findByClassName(String className);
}

