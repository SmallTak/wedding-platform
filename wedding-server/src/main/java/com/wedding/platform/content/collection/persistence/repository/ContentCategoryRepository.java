package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface ContentCategoryRepository extends JpaRepository<ContentCategory, Long> {

    Optional<ContentCategory> findByIdAndDeletedFalse(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ContentCategory c where c.id = :id and c.deleted = false")
    Optional<ContentCategory> lockById(@Param("id") Long id);

    boolean existsByParentIdAndDeletedFalse(Long parentId);

    List<ContentCategory> findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc();

    List<ContentCategory> findAllByStatusAndDeletedFalseOrderBySortOrderAscCreatedAtAsc(String status);

    default List<ContentCategory> findActiveHierarchy() {
        var active = findAllByStatusAndDeletedFalseOrderBySortOrderAscCreatedAtAsc("ACTIVE");
        var ids = active.stream().map(ContentCategory::getId).collect(java.util.stream.Collectors.toSet());
        return active.stream().filter(c -> c.getParentId() == null || ids.contains(c.getParentId())).toList();
    }

    boolean existsByNameIgnoreCaseAndDeletedFalse(String name);

    boolean existsByNameIgnoreCaseAndDeletedFalseAndIdNot(String name, Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
