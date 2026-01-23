package com.redmine.repository;

import com.redmine.model.entity.Document;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

  List<Document> findByProjectId(Long projectId);

  List<Document> findByProjectIdAndCategoryId(Long projectId, Long categoryId);

  List<Document> findByCategoryId(Long categoryId);
}
