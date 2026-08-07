package com.adjectus.silver.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.adjectus.silver.entity.Client;
import com.adjectus.silver.repository.ClientRepository;

@Service
public class ClientService {
  private final ClientRepository repo;

  public ClientService(ClientRepository clientRepository) {
    this.repo = clientRepository;
  }

  public Page<Client> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Optional<Client> getOne(long id) {
    return repo.findById(id);
  }

  public List<Client> getMany(List<Long> ids) {
    return repo.findAllById(ids);
  }

  public Client create(Client auditor) {
    return repo.save(auditor);
  }

  public Client update(Client auditor) {
    return repo.save(auditor);
  }

  public void delete(Client auditor) {
    repo.delete(auditor);
  }

  public Optional<Client> findByName(String name) {
    return repo.findByName(name);
  }
}
