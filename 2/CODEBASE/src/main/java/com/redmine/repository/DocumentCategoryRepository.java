package com.redmine.repository;

import com.redmine.model.entity.DocumentCategory;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DocumentCategoryRepository extends JpaRepository<DocumentCategory, Long> {

  List<DocumentCategory> findByProjectIdIsNullOrderByPositionAsc();

  List<DocumentCategory> findByProjectIdOrderByPositionAsc(Long projectId);

  Optional<DocumentCategory> findByIsDefaultTrue();

  Optional<DocumentCategory> findByNameAndProjectIdIsNull(String name);
}
