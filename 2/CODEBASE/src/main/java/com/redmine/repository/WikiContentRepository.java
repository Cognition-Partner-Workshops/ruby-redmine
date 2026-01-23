package com.redmine.repository;

import com.redmine.model.entity.WikiContent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WikiContentRepository extends JpaRepository<WikiContent, Long> {

  Optional<WikiContent> findByPageId(Long pageId);

  @Query(
      "SELECT wc FROM WikiContent wc "
          + "JOIN FETCH wc.page wp "
          + "WHERE wp.id = :pageId")
  Optional<WikiContent> findByPageIdWithPage(@Param("pageId") Long pageId);

  @Query(
      "SELECT wc FROM WikiContent wc "
          + "LEFT JOIN FETCH wc.author "
          + "WHERE wc.pageId = :pageId")
  Optional<WikiContent> findByPageIdWithAuthor(@Param("pageId") Long pageId);

  void deleteByPageId(Long pageId);
}
