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
          (c.createdByEmail IS NOT NULL AND LOWER(TRIM(c.createdByEmail)) = LOWER(TRIM(:pmEmail)))
          OR EXISTS (
            SELECT 1 FROM Audit a
            JOIN a.store s
            JOIN s.brand b
            LEFT JOIN a.proforma pi
            LEFT JOIN pi.projectManager pm
            WHERE b.client = c
              AND (
                (pm IS NOT NULL AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail)))
                OR EXISTS (
                  SELECT 1 FROM AssignedEmployee ae
                  WHERE ae.audit = a AND LOWER(TRIM(ae.internalAuditor.email)) = LOWER(TRIM(:pmEmail))
                )
              )
          )
        )
        AND (:active IS NULL OR c.active = :active)
        AND (:q IS NULL OR :q = '' OR LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(c.regionalBizMgr) LIKE LOWER(CONCAT('%', :q, '%')))
      """,
      countQuery = """
        SELECT COUNT(DISTINCT c.id) FROM Client c
        WHERE (
          (c.createdByEmail IS NOT NULL AND LOWER(TRIM(c.createdByEmail)) = LOWER(TRIM(:pmEmail)))
          OR EXISTS (
            SELECT 1 FROM Audit a
            JOIN a.store s
            JOIN s.brand b
            LEFT JOIN a.proforma pi
            LEFT JOIN pi.projectManager pm
            WHERE b.client = c
              AND (
                (pm IS NOT NULL AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail)))
                OR EXISTS (
                  SELECT 1 FROM AssignedEmployee ae
                  WHERE ae.audit = a AND LOWER(TRIM(ae.internalAuditor.email)) = LOWER(TRIM(:pmEmail))
                )
              )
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
        (c.createdByEmail IS NOT NULL AND LOWER(TRIM(c.createdByEmail)) = LOWER(TRIM(:pmEmail)))
        OR EXISTS (
          SELECT 1 FROM Audit a
          JOIN a.store s
          JOIN s.brand b
          LEFT JOIN a.proforma pi
          LEFT JOIN pi.projectManager pm
          WHERE b.client = c
            AND (
              (pm IS NOT NULL AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail)))
              OR EXISTS (
                SELECT 1 FROM AssignedEmployee ae
                WHERE ae.audit = a AND LOWER(TRIM(ae.internalAuditor.email)) = LOWER(TRIM(:pmEmail))
              )
            )
        )
      )
  """)
  boolean isClientManagedOrCreatedByPm(@Param("id") Long id, @Param("pmEmail") String pmEmail);
}
