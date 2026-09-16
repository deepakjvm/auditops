package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.Client;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface BrandRepository
    extends JpaRepository<Brand, Long>, JpaSpecificationExecutor<Brand> {
  Optional<Brand> findFirstByClient(Client client);

  Optional<Brand> findByNameAndClient(String name, Client client);

  List<Brand> findByClientId(Long clientId);

  Page<Brand> findByClientId(Long clientId, Pageable pageable);

  List<Brand> findByIdIn(List<Long> ids);

  Page<Brand> findByNameContainingIgnoreCase(String name, Pageable pageable);
}
