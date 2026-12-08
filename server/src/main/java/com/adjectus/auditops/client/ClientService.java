package com.adjectus.auditops.client;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.brand.BrandRepository;
import com.adjectus.auditops.client.dto.ClientResponse;

@Service
public class ClientService {
  private final ClientRepository repo;
  private final AuditRepository auditRepo;
  private final BrandRepository brandRepo;

  @Autowired
  public ClientService(
      ClientRepository clientRepository,
      @Autowired(required = false) AuditRepository auditRepository,
      @Autowired(required = false) BrandRepository brandRepository) {
    this.repo = clientRepository;
    this.auditRepo = auditRepository;
    this.brandRepo = brandRepository;
  }

  public ClientService(ClientRepository clientRepository) {
    this(clientRepository, null, null);
  }

  public ClientService(ClientRepository clientRepository, BrandRepository brandRepository) {
    this(clientRepository, null, brandRepository);
  }

  public boolean hasOngoingAudits(Long clientId) {
    return auditRepo != null && clientId != null && auditRepo.hasOngoingAuditsForClient(clientId);
  }

  public Set<Long> getClientIdsWithOngoingAudits() {
    return auditRepo != null
        ? new HashSet<>(auditRepo.findClientIdsWithOngoingAudits())
        : Collections.emptySet();
  }

  public ClientResponse toResponse(Client client) {
    if (client == null) return null;
    List<Brand> brands = (brandRepo != null && client.getId() != null)
        ? brandRepo.findByClientId(client.getId())
        : Collections.emptyList();
    return ClientResponse.from(client, hasOngoingAudits(client.getId()), brands);
  }

  public ClientResponse toResponse(Client client, Set<Long> ongoingSet) {
    if (client == null) return null;
    List<Brand> brands = (brandRepo != null && client.getId() != null)
        ? brandRepo.findByClientId(client.getId())
        : Collections.emptyList();
    return ClientResponse.from(
        client,
        ongoingSet != null && ongoingSet.contains(client.getId()),
        brands);
  }

  public List<ClientResponse> toResponses(List<Client> clients) {
    if (clients == null || clients.isEmpty()) return Collections.emptyList();
    Set<Long> ongoingSet = getClientIdsWithOngoingAudits();

    List<Long> clientIds = clients.stream()
        .map(Client::getId)
        .filter(Objects::nonNull)
        .toList();

    Map<Long, List<Brand>> brandsByClientId = Collections.emptyMap();
    if (brandRepo != null && !clientIds.isEmpty()) {
      brandsByClientId = brandRepo.findByClientIdIn(clientIds).stream()
          .filter(b -> b.getClient() != null && b.getClient().getId() != null)
          .collect(Collectors.groupingBy(b -> b.getClient().getId()));
    }

    final Map<Long, List<Brand>> finalBrandsMap = brandsByClientId;
    return clients.stream()
        .map(c -> {
          boolean hasOngoing = ongoingSet.contains(c.getId());
          List<Brand> clientBrands = finalBrandsMap.getOrDefault(c.getId(), Collections.emptyList());
          return ClientResponse.from(c, hasOngoing, clientBrands);
        })
        .toList();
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

  public List<ProjectManager> findOtherManagingPmsForClient(Long clientId, Long pmId) {
    if (clientId == null || pmId == null) {
      return Collections.emptyList();
    }
    return repo.findOtherManagingPmsForClient(clientId, pmId);
  }

  public List<ProjectManager> findManagingPmsForClient(Long clientId) {
    if (clientId == null) {
      return Collections.emptyList();
    }
    return repo.findManagingPmsForClient(clientId);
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

  @Transactional
  public void delete(Client client) {
    if (brandRepo != null && client.getId() != null) {
      List<Brand> brands = brandRepo.findByClientId(client.getId());
      if (!brands.isEmpty()) {
        brandRepo.deleteAll(brands);
      }
    }
    repo.delete(client);
  }
}
