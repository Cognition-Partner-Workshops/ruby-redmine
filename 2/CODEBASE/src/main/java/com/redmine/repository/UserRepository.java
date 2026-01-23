package com.redmine.repository;

import com.redmine.model.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByLogin(String login);

  @Query(
      """
        SELECT u FROM User u
        WHERE u.id = (
            SELECT t.userId FROM Token t
            WHERE t.value = :apiKey AND t.action = 'api'
        )
        """)
  Optional<User> findByApiKey(@Param("apiKey") String apiKey);

  @Query(
      """
        SELECT u FROM User u
        WHERE u.id = (
            SELECT t.userId FROM Token t
            WHERE t.value = :sessionToken AND t.action = 'session'
        )
        """)
  Optional<User> findBySessionToken(@Param("sessionToken") String sessionToken);
}
