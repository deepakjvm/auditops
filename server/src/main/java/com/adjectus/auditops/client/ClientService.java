package com.adjectus.auditops.client;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class ClientService {
  private final ClientRepository repo;

  public ClientService(ClientRepository clientRepository) {
    this.repo = clientRepository;
  }

  public Page<Client> getAll(Pageable pageable) {
    return getAll(null, pageable);
  }

  public Page<Client> getAll(Boolean active, Pageable pageable) {
    if (active == null) {
      return repo.findAll(pageable);
    }
    return repo.findAll((root, query, cb) -> cb.equal(root.get("active"), active), pageable);
  }

  public Page<Client> getAllWithFilter(String q, Pageable pageable) {
    return getAllWithFilter(q, null, null, pageable);
  }

  public Page<Client> getAllWithFilter(String q, Boolean active, Pageable pageable) {
    return getAllWithFilter(q, active, null, pageable);
  }

  public Page<Client> getAllWithFilter(
      String q, Boolean active, String createdByEmail, Pageable pageable) {
    if ((q == null || q.isBlank())
        && active == null
        && (createdByEmail == null || createdByEmail.isBlank())) {
      return repo.findAll(pageable);
    }
    return repo.findAll(
        (root, query, cb) -> {
          List<Predicate> predicates = new ArrayList<>();
          if (createdByEmail != null && !createdByEmail.isBlank()) {
            predicates.add(
                cb.equal(
                    cb.lower(root.get("createdByEmail")),
                    createdByEmail.trim().toLowerCase()));
          }
          if (q != null && !q.isBlank()) {
            String search = "%" + q.trim().toLowerCase() + "%";
            var name = cb.like(cb.lower(root.get("name")), search);
            var rbm = cb.like(cb.lower(root.get("regionalBizMgr")), search);
            predicates.add(cb.or(name, rbm));
          }
          if (active != null) {
            predicates.add(cb.equal(root.get("active"), active));
          }
          return cb.and(predicates.toArray(new Predicate[0]));
        },
        pageable);
  }

  public Page<Client> getClientsManagedByPm(
      String pmEmail, String q, Boolean active, Pageable pageable) {
    if (pmEmail == null || pmEmail.isBlank()) {
      return Page.empty(pageable);
    }
    String query = (q != null && !q.isBlank()) ? q.trim() : null;
    return repo.findClientsManagedByPm(pmEmail.trim(), query, active, pageable);
  }

  public Page<Client> getClientsManagedByPm(String pmEmail, String q, Pageable pageable) {
    return getClientsManagedByPm(pmEmail, q, null, pageable);
  }

  public boolean isClientManagedOrCreatedByPm(Long id, String pmEmail) {
    if (id == null || pmEmail == null || pmEmail.isBlank()) {
      return false;
    }
    return repo.isClientManagedOrCreatedByPm(id, pmEmail.trim());
  }

  public Optional<Client> getOne(long id) {
    return repo.findById(id);
  }

  public List<Client> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Client create(Client client) {
    return repo.save(client);
  }

  public Client update(Client client) {
    return repo.save(client);
  }

  public void delete(Client client) {
    repo.delete(client);
  }
}
