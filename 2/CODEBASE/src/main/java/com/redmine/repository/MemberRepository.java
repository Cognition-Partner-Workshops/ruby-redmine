package com.redmine.repository;

import com.redmine.model.entity.Member;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {

  @Query(
      """
        SELECT m FROM Member m
        LEFT JOIN FETCH m.roles
        WHERE m.userId = :userId AND m.projectId = :projectId
        """)
  Optional<Member> findByUserIdAndProjectId(
      @Param("userId") Long userId, @Param("projectId") Long projectId);

  @Query(
      """
        SELECT m FROM Member m
        LEFT JOIN FETCH m.roles
        WHERE m.userId = :userId
        """)
  List<Member> findByUserId(@Param("userId") Long userId);

  List<Member> findByProjectId(Long projectId);

  @Query(
      """
        SELECT m FROM Member m
        LEFT JOIN FETCH m.roles
        LEFT JOIN FETCH m.user
        WHERE m.projectId = :projectId
        ORDER BY m.id
        """)
  List<Member> findByProjectIdWithRoles(@Param("projectId") Long projectId);

  long countByProjectId(Long projectId);
}
