package com.redmine.repository;

import com.redmine.model.entity.Version;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface VersionRepository extends JpaRepository<Version, Long> {

  @Query(
      """
        SELECT v FROM Version v
        WHERE v.projectId = :projectId
        ORDER BY
          CASE WHEN v.effectiveDate IS NULL THEN 1 ELSE 0 END,
          v.effectiveDate,
          v.name,
          v.id
        """)
  List<Version> findByProjectIdSorted(@Param("projectId") Long projectId);

  List<Version> findByProjectId(Long projectId);

  @Query(
      """
        SELECT v FROM Version v
        WHERE v.projectId = :projectId AND v.status = :status
        ORDER BY
          CASE WHEN v.effectiveDate IS NULL THEN 1 ELSE 0 END,
          v.effectiveDate,
          v.name,
          v.id
        """)
  List<Version> findByProjectIdAndStatusSorted(
      @Param("projectId") Long projectId, @Param("status") String status);
}
