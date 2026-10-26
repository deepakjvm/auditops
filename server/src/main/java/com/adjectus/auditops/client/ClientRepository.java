package com.adjectus.auditops.client;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ClientRepository
    extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {
  Optional<Client> findByName(String name);

  Optional<Client> findByNameIgnoreCase(String name);

  List<Client> findByIdIn(List<Long> ids);

  Page<Client> findByNameContainingIgnoreCaseOrRegionalBizMgrContainingIgnoreCase(
      String name, String regionalBizMgr, Pageable pageable);
}
