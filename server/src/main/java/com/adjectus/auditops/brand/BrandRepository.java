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
}
