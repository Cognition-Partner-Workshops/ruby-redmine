package com.redmine.repository;

import com.redmine.model.entity.Role;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

  Optional<Role> findByBuiltin(Integer builtin);

  Optional<Role> findByName(String name);
}
