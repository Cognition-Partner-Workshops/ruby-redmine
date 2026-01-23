package com.redmine.repository;

import com.redmine.model.entity.Enumeration;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface EnumerationRepository extends JpaRepository<Enumeration, Long> {

  @Query("SELECT e FROM Enumeration e WHERE e.id = :id AND TYPE(e) = TimeEntryActivity")
  Optional<Enumeration> findTimeEntryActivityById(@Param("id") Long id);
}
