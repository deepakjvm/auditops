package com.adjectus.auditops.brand;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class BrandService {
  private final BrandRepository repo;

  public BrandService(BrandRepository brandRepository) {
    this.repo = brandRepository;
  }

  public Page<Brand> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public List<Brand> getByClientId(Long clientId) {
    return repo.findByClientId(clientId);
  }

  public Page<Brand> getAllWithFilters(Long clientId, String q, Pageable pageable) {
    Specification<Brand> spec =
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new java.util.ArrayList<>();
          if (clientId != null) {
            predicates.add(cb.equal(root.get("client").get("id"), clientId));
          }
          if (q != null && !q.isBlank()) {
            String pattern = "%" + q.toLowerCase().trim() + "%";
            predicates.add(cb.like(cb.lower(root.get("name")), pattern));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

    return repo.findAll(spec, pageable);
  }

  public Optional<Brand> getOne(long id) {
    return repo.findById(id);
  }

  public List<Brand> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Brand create(Brand brand) {
    return repo.save(brand);
  }

  public Brand update(Brand brand) {
    return repo.save(brand);
  }

  public void delete(Brand brand) {
    repo.delete(brand);
  }

  public boolean existsBrandWithNameForPm(String name, String pmEmail, Long excludeBrandId) {
    if (name == null || name.isBlank() || pmEmail == null || pmEmail.isBlank()) {
      return false;
    }
    return repo.existsBrandWithNameForPm(name.trim(), pmEmail.trim(), excludeBrandId);
  }

  public boolean existsByNameAndClient(String name, Long clientId, Long excludeBrandId) {
    if (name == null || name.isBlank() || clientId == null) {
      return false;
    }
    if (excludeBrandId == null) {
      return repo.existsByNameIgnoreCaseAndClientId(name.trim(), clientId);
    }
    return repo.existsByNameIgnoreCaseAndClientIdAndIdNot(name.trim(), clientId, excludeBrandId);
  }
}
