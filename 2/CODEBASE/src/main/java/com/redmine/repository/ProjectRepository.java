package com.redmine.repository;

import com.redmine.model.entity.Project;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

  Optional<Project> findByIdentifier(String identifier);

  @Query(
      """
        SELECT p FROM Project p
        WHERE p.status = :status
        ORDER BY p.lft, p.name
        """)
  Page<Project> findByStatus(@Param("status") int status, Pageable pageable);

  @Query(
      """
        SELECT p FROM Project p
        WHERE p.status = :status AND p.isPublic = true
        ORDER BY p.lft, p.name
        """)
  Page<Project> findPublicByStatus(@Param("status") int status, Pageable pageable);

  @Query(
      """
        SELECT p FROM Project p
        WHERE p.status = :status
        AND (p.isPublic = true OR p.id IN :memberProjectIds)
        ORDER BY p.lft, p.name
        """)
  Page<Project> findVisibleByStatus(
      @Param("status") int status,
      @Param("memberProjectIds") List<Long> memberProjectIds,
      Pageable pageable);

  @Query(
      """
        SELECT p FROM Project p
        ORDER BY p.lft, p.name
        """)
  Page<Project> findAllSorted(Pageable pageable);

  @Query(
      """
        SELECT p FROM Project p
        WHERE p.isPublic = true
        ORDER BY p.lft, p.name
        """)
  Page<Project> findAllPublicSorted(Pageable pageable);

  @Query(
      """
        SELECT p FROM Project p
        WHERE p.isPublic = true OR p.id IN :memberProjectIds
        ORDER BY p.lft, p.name
        """)
  Page<Project> findAllVisibleSorted(
      @Param("memberProjectIds") List<Long> memberProjectIds, Pageable pageable);
}
