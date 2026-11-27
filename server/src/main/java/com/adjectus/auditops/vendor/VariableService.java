package com.adjectus.auditops.vendor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
public class VariableService {
  private final VariableRepository repo;
  private final VendorRepository vendorRepo;

  @org.springframework.beans.factory.annotation.Autowired
  public VariableService(
      VariableRepository variableRepository,
      @org.springframework.beans.factory.annotation.Autowired(required = false)
          VendorRepository vendorRepository) {
    this.repo = variableRepository;
    this.vendorRepo = vendorRepository;
  }

  public VariableService(VariableRepository variableRepository) {
    this(variableRepository, null);
  }

  public synchronized Variable ensureVariableForVendor(Vendor vendor) {
    if (vendor == null) {
      return null;
    }
    String vendorName = vendor.getName() != null ? vendor.getName().trim() : "";
    if (vendorName.isBlank()) {
      return null;
    }
    String vendorPhone = vendor.getPhoneNum() != null ? vendor.getPhoneNum().trim() : "";
    if (vendor.getId() != null) {
      List<Variable> existingVars = repo.findByVendorId(vendor.getId());
      for (Variable var : existingVars) {
        boolean nameMatches =
            var.getName() != null && var.getName().trim().equalsIgnoreCase(vendorName);
        boolean phoneMatches =
            !vendorPhone.isBlank()
                && var.getPhoneNum() != null
                && var.getPhoneNum().trim().equals(vendorPhone);
        if (nameMatches || phoneMatches) {
          boolean changed = false;
          if (!vendorName.equals(var.getName())) {
            var.setName(vendorName);
            changed = true;
          }
          if (!vendorPhone.isBlank() && !vendorPhone.equals(var.getPhoneNum())) {
            var.setPhoneNum(vendorPhone);
            changed = true;
          }
          return changed ? repo.save(var) : var;
        }
      }
    }

    Variable selfAgent = new Variable();
    selfAgent.setName(vendorName);
    selfAgent.setPhoneNum(!vendorPhone.isBlank() ? vendorPhone : null);
    selfAgent.setVendor(vendor);
    selfAgent.setRole("ROLE_AUDITOR");
    selfAgent.setLocation("Vendor");
    return repo.save(selfAgent);
  }

  public List<Variable> getAll() {
    return repo.findAll();
  }

  public Page<Variable> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public List<Variable> getByVendorId(Long vendorId) {
    if (vendorId != null && vendorRepo != null) {
      vendorRepo.findById(vendorId).ifPresent(this::ensureVariableForVendor);
    }
    return repo.findByVendorId(vendorId);
  }

  public List<Variable> getByVendorIds(List<Long> vendorIds) {
    if (vendorIds == null || vendorIds.isEmpty()) {
      return List.of();
    }
    if (vendorRepo != null) {
      for (Long vId : vendorIds) {
        if (vId != null) {
          vendorRepo.findById(vId).ifPresent(this::ensureVariableForVendor);
        }
      }
    }
    return repo.findByVendorIdIn(vendorIds);
  }

  public Page<Variable> getAllWithFilters(Long vendorId, String q, Pageable pageable) {
    if (vendorId != null && vendorRepo != null) {
      vendorRepo.findById(vendorId).ifPresent(this::ensureVariableForVendor);
    }
    Specification<Variable> spec =
        (root, query, cb) -> {
          List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
          if (vendorId != null) {
            predicates.add(cb.equal(root.get("vendor").get("id"), vendorId));
          }
          if (q != null && !q.isBlank()) {
            String pattern = "%" + q.toLowerCase().trim() + "%";
            predicates.add(
                cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("phoneNum")), pattern),
                    cb.like(cb.lower(root.get("location")), pattern)));
          }
          return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

    return repo.findAll(spec, pageable);
  }

  public Optional<Variable> getOne(long id) {
    return repo.findById(id);
  }

  public List<Variable> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Variable create(Variable variable) {
    return repo.save(variable);
  }

  public Variable update(Variable variable) {
    return repo.save(variable);
  }

  public void delete(Variable variable) {
    repo.delete(variable);
  }
}
