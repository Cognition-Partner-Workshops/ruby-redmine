package com.redmine.repository;

import com.redmine.model.entity.TimeEntry;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TimeEntryRepository extends JpaRepository<TimeEntry, Long> {

  Page<TimeEntry> findByProjectId(Long projectId, Pageable pageable);

  Page<TimeEntry> findByUserId(Long userId, Pageable pageable);

  Page<TimeEntry> findByIssueId(Long issueId, Pageable pageable);

  @Query(
      """
        SELECT te FROM TimeEntry te
        WHERE (:projectId IS NULL OR te.projectId = :projectId)
        AND (:userId IS NULL OR te.userId = :userId)
        AND (:issueId IS NULL OR te.issueId = :issueId)
        AND (:activityId IS NULL OR te.activityId = :activityId)
        AND (:fromDate IS NULL OR te.spentOn >= :fromDate)
        AND (:toDate IS NULL OR te.spentOn <= :toDate)
        """)
  Page<TimeEntry> findWithFilters(
      @Param("projectId") Long projectId,
      @Param("userId") Long userId,
      @Param("issueId") Long issueId,
      @Param("activityId") Long activityId,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate,
      Pageable pageable);

  @Query(
      """
        SELECT SUM(te.hours) FROM TimeEntry te
        WHERE te.userId = :userId
        AND te.spentOn = :spentOn
        AND (:excludeId IS NULL OR te.id != :excludeId)
        """)
  Double sumHoursForUserAndDay(
      @Param("userId") Long userId,
      @Param("spentOn") LocalDate spentOn,
      @Param("excludeId") Long excludeId);

  List<TimeEntry> findByProjectIdAndSpentOnBetween(
      Long projectId, LocalDate fromDate, LocalDate toDate);
}
