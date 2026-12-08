package com.adjectus.auditops.client;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientRepository
    extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {
  Optional<Client> findByName(String name);

  Optional<Client> findByNameIgnoreCase(String name);

  Optional<Client> findFirstByNameIgnoreCase(String name);

  List<Client> findByIdIn(List<Long> ids);

  Page<Client> findByNameContainingIgnoreCaseOrRegionalBizMgrContainingIgnoreCase(
      String name, String regionalBizMgr, Pageable pageable);

  @Query(
      value = """
        SELECT DISTINCT c FROM Client c
        WHERE (
          (c.createdByPm IS NOT NULL AND LOWER(TRIM(c.createdByPm.email)) = LOWER(TRIM(:pmEmail)))
          OR EXISTS (
            SELECT 1 FROM Audit a
            JOIN a.store s
            JOIN s.brand b
            JOIN a.proforma pi
            JOIN pi.projectManager pm
            WHERE b.client = c
              AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail))
          )
        )
        AND (:active IS NULL OR c.active = :active)
        AND (:q IS NULL OR :q = '' OR LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(c.regionalBizMgr) LIKE LOWER(CONCAT('%', :q, '%')))
      """,
      countQuery = """
        SELECT COUNT(DISTINCT c.id) FROM Client c
        WHERE (
          (c.createdByPm IS NOT NULL AND LOWER(TRIM(c.createdByPm.email)) = LOWER(TRIM(:pmEmail)))
          OR EXISTS (
            SELECT 1 FROM Audit a
            JOIN a.store s
            JOIN s.brand b
            JOIN a.proforma pi
            JOIN pi.projectManager pm
            WHERE b.client = c
              AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail))
          )
        )
        AND (:active IS NULL OR c.active = :active)
        AND (:q IS NULL OR :q = '' OR LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(c.regionalBizMgr) LIKE LOWER(CONCAT('%', :q, '%')))
      """)
  Page<Client> findClientsManagedByPm(
      @Param("pmEmail") String pmEmail,
      @Param("q") String q,
      @Param("active") Boolean active,
      Pageable pageable);

  @Query("""
    SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END
    FROM Client c
    WHERE c.id = :id
      AND (
        (c.createdByPm IS NOT NULL AND LOWER(TRIM(c.createdByPm.email)) = LOWER(TRIM(:pmEmail)))
        OR EXISTS (
          SELECT 1 FROM Audit a
          JOIN a.store s
          JOIN s.brand b
          JOIN a.proforma pi
          JOIN pi.projectManager pm
          WHERE b.client = c
            AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail))
        )
      )
  """)
  boolean isClientManagedOrCreatedByPm(@Param("id") Long id, @Param("pmEmail") String pmEmail);

  @Query("""
    SELECT DISTINCT pm FROM com.adjectus.auditops.auth.ProjectManager pm
    WHERE pm.id <> :pmId
      AND (
        EXISTS (
          SELECT 1 FROM Client c
          WHERE c.id = :clientId AND c.createdByPm = pm
        )
        OR EXISTS (
          SELECT 1 FROM Audit a
          JOIN a.store s
          JOIN s.brand b
          JOIN a.proforma pi
          WHERE b.client.id = :clientId
            AND pi.projectManager = pm
        )
      )
  """)
  List<com.adjectus.auditops.auth.ProjectManager> findOtherManagingPmsForClient(
      @Param("clientId") Long clientId, @Param("pmId") Long pmId);

  @Query("""
    SELECT DISTINCT pm FROM com.adjectus.auditops.auth.ProjectManager pm
    WHERE EXISTS (
      SELECT 1 FROM Client c
      WHERE c.id = :clientId AND c.createdByPm = pm
    )
    OR EXISTS (
      SELECT 1 FROM Audit a
      JOIN a.store s
      JOIN s.brand b
      JOIN a.proforma pi
      WHERE b.client.id = :clientId
        AND pi.projectManager = pm
    )
  """)
  List<com.adjectus.auditops.auth.ProjectManager> findManagingPmsForClient(
      @Param("clientId") Long clientId);
}
