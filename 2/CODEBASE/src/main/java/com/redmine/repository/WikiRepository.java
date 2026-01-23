package com.redmine.repository;

import com.redmine.model.entity.Wiki;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WikiRepository extends JpaRepository<Wiki, Long> {

  Optional<Wiki> findByProjectId(Long projectId);

  @Query("SELECT w FROM Wiki w JOIN w.project p WHERE p.identifier = :identifier")
  Optional<Wiki> findByProjectIdentifier(@Param("identifier") String identifier);

  boolean existsByProjectId(Long projectId);
}
