package com.adjectus.auditops.brand;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.adjectus.auditops.client.Client;

public interface BrandRepository
    extends JpaRepository<Brand, Long>, JpaSpecificationExecutor<Brand> {
  Optional<Brand> findFirstByClient(Client client);

  Optional<Brand> findByNameAndClient(String name, Client client);

  Optional<Brand> findFirstByNameAndClient(String name, Client client);

  Optional<Brand> findByNameIgnoreCaseAndClient(String name, Client client);

  Optional<Brand> findFirstByNameIgnoreCaseAndClient(String name, Client client);

  List<Brand> findByNameIgnoreCase(String name);

  Optional<Brand> findFirstByNameIgnoreCase(String name);

  List<Brand> findByClientId(Long clientId);

  List<Brand> findByClientIdIn(Collection<Long> clientIds);

  Page<Brand> findByClientId(Long clientId, Pageable pageable);

  List<Brand> findByIdIn(List<Long> ids);

  Page<Brand> findByNameContainingIgnoreCase(String name, Pageable pageable);

  boolean existsByNameIgnoreCaseAndClientId(String name, Long clientId);

  boolean existsByNameIgnoreCaseAndClientIdAndIdNot(String name, Long clientId, Long id);

  @Query("""
    SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END
    FROM Brand b
    JOIN b.client c
    WHERE LOWER(TRIM(b.name)) = LOWER(TRIM(:name))
      AND (:excludeBrandId IS NULL OR b.id <> :excludeBrandId)
      AND (
        (c.createdByPm IS NOT NULL AND LOWER(TRIM(c.createdByPm.email)) = LOWER(TRIM(:pmEmail)))
        OR EXISTS (
          SELECT 1 FROM Audit a
          JOIN a.store s
          JOIN s.brand ab
          JOIN a.proforma pi
          JOIN pi.projectManager pm
          WHERE ab.client = c
            AND LOWER(TRIM(pm.email)) = LOWER(TRIM(:pmEmail))
        )
      )
  """)
  boolean existsBrandWithNameForPm(
      @Param("name") String name,
      @Param("pmEmail") String pmEmail,
      @Param("excludeBrandId") Long excludeBrandId);
}
