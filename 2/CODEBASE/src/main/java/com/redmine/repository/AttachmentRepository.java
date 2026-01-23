package com.redmine.repository;

import com.redmine.model.entity.Attachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

  List<Attachment> findByContainerIdAndContainerType(Long containerId, String containerType);

  List<Attachment> findByAuthorId(Long authorId);

  List<Attachment> findByContainerType(String containerType);
}
