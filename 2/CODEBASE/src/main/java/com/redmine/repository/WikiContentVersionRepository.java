package com.redmine.repository;

import com.redmine.model.entity.WikiContentVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WikiContentVersionRepository extends JpaRepository<WikiContentVersion, Long> {

  List<WikiContentVersion> findByWikiContentId(Long wikiContentId);

  @Query(
      "SELECT wcv FROM WikiContentVersion wcv "
          + "WHERE wcv.wikiContentId = :wikiContentId "
          + "ORDER BY wcv.version DESC")
  List<WikiContentVersion> findByWikiContentIdOrderByVersionDesc(
      @Param("wikiContentId") Long wikiContentId);

  @Query(
      "SELECT wcv FROM WikiContentVersion wcv "
          + "LEFT JOIN FETCH wcv.author "
          + "WHERE wcv.wikiContentId = :wikiContentId "
          + "ORDER BY wcv.version DESC")
  List<WikiContentVersion> findByWikiContentIdWithAuthorOrderByVersionDesc(
      @Param("wikiContentId") Long wikiContentId);

  @Query(
      "SELECT wcv FROM WikiContentVersion wcv "
          + "WHERE wcv.wikiContentId = :wikiContentId "
          + "ORDER BY wcv.version DESC")
  Page<WikiContentVersion> findByWikiContentIdOrderByVersionDesc(
      @Param("wikiContentId") Long wikiContentId, Pageable pageable);

  Optional<WikiContentVersion> findByWikiContentIdAndVersion(Long wikiContentId, Integer version);

  @Query(
      "SELECT wcv FROM WikiContentVersion wcv "
          + "WHERE wcv.pageId = :pageId "
          + "ORDER BY wcv.version DESC")
  List<WikiContentVersion> findByPageIdOrderByVersionDesc(@Param("pageId") Long pageId);

  @Query(
      "SELECT wcv FROM WikiContentVersion wcv "
          + "LEFT JOIN FETCH wcv.author "
          + "WHERE wcv.pageId = :pageId "
          + "ORDER BY wcv.version DESC")
  List<WikiContentVersion> findByPageIdWithAuthorOrderByVersionDesc(@Param("pageId") Long pageId);

  @Query(
      "SELECT wcv FROM WikiContentVersion wcv "
          + "WHERE wcv.pageId = :pageId "
          + "ORDER BY wcv.version DESC")
  Page<WikiContentVersion> findByPageIdOrderByVersionDesc(
      @Param("pageId") Long pageId, Pageable pageable);

  void deleteByWikiContentId(Long wikiContentId);

  long countByWikiContentId(Long wikiContentId);

  long countByPageId(Long pageId);
}
