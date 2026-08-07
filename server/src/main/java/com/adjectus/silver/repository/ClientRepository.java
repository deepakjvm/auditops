package com.adjectus.silver.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.adjectus.silver.entity.Client;

public interface ClientRepository extends JpaRepository<Client, Long> {
  Optional<Client> findByName(String name);
}
