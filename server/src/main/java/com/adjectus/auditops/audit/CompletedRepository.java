package com.adjectus.auditops.audit;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompletedRepository extends JpaRepository<Completed, Long> {
  @Query("SELECT c FROM Completed c WHERE c.storagePurged = false AND c.submittedAt IS NOT NULL AND c.submittedAt < :cutoffDateTime")
  List<Completed> findOldCompletedForRetention(
      @Param("cutoffDateTime") LocalDateTime cutoffDateTime);
}
