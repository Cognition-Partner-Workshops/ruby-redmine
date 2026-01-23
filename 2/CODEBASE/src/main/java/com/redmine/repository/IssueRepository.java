package com.redmine.repository;

import com.redmine.model.entity.Issue;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IssueRepository extends JpaRepository<Issue, Long> {

  Optional<Issue> findById(Long id);
}
