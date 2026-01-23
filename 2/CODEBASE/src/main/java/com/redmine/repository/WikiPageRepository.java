package com.redmine.repository;

import com.redmine.model.entity.WikiPage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WikiPageRepository extends JpaRepository<WikiPage, Long> {

  List<WikiPage> findByWikiId(Long wikiId);

  @Query("SELECT wp FROM WikiPage wp WHERE wp.wikiId = :wikiId AND LOWER(wp.title) = LOWER(:title)")
  Optional<WikiPage> findByWikiIdAndTitleIgnoreCase(
      @Param("wikiId") Long wikiId, @Param("title") String title);

  @Query(
      "SELECT wp FROM WikiPage wp "
          + "JOIN wp.wiki w "
          + "JOIN w.project p "
          + "WHERE p.identifier = :projectIdentifier AND LOWER(wp.title) = LOWER(:title)")
  Optional<WikiPage> findByProjectIdentifierAndTitleIgnoreCase(
      @Param("projectIdentifier") String projectIdentifier, @Param("title") String title);

  @Query(
      "SELECT wp FROM WikiPage wp "
          + "JOIN wp.wiki w "
          + "WHERE w.projectId = :projectId AND LOWER(wp.title) = LOWER(:title)")
  Optional<WikiPage> findByProjectIdAndTitleIgnoreCase(
      @Param("projectId") Long projectId, @Param("title") String title);

  @Query("SELECT wp FROM WikiPage wp JOIN FETCH wp.wiki WHERE wp.wikiId = :wikiId")
  List<WikiPage> findByWikiIdWithWiki(@Param("wikiId") Long wikiId);

  @Query(
      "SELECT wp FROM WikiPage wp "
          + "LEFT JOIN FETCH wp.content "
          + "LEFT JOIN FETCH wp.parent "
          + "WHERE wp.wikiId = :wikiId "
          + "ORDER BY wp.title")
  List<WikiPage> findByWikiIdWithContentAndParent(@Param("wikiId") Long wikiId);

  boolean existsByWikiIdAndTitle(Long wikiId, String title);

  @Query("SELECT COUNT(wp) > 0 FROM WikiPage wp WHERE wp.parentId = :pageId")
  boolean hasChildren(@Param("pageId") Long pageId);

  List<WikiPage> findByParentId(Long parentId);
}
