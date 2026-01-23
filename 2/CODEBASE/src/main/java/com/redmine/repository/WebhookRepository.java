package com.redmine.repository;

import com.redmine.model.entity.Webhook;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface WebhookRepository extends JpaRepository<Webhook, Long> {

  List<Webhook> findByEnabledTrue();

  @Query(
      """
        SELECT DISTINCT w FROM Webhook w
        WHERE w.enabled = true
        AND (w.allProjects = true
             OR w.id IN (SELECT pw.webhookId FROM ProjectWebhook pw WHERE pw.projectId = :projectId))
        """)
  List<Webhook> findEnabledWebhooksForProject(@Param("projectId") Long projectId);

  @Query(
      """
        SELECT w FROM Webhook w
        WHERE w.enabled = true
        AND w.allProjects = true
        """)
  List<Webhook> findEnabledGlobalWebhooks();
}
