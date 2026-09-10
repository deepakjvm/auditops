package com.adjectus.silver.repository;

import com.adjectus.silver.entity.Client;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientRepository extends JpaRepository<Client, Long> {
  Optional<Client> findByName(String name);

  List<Client> findByIdIn(List<Long> ids);
}
