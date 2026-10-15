package com.adjectus.auditops.freelancer;

import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FreelancerService {
  private final FreelancerRepository repo;

  public Page<Freelancer> getAll(Pageable pageable) {
    return repo.findAll(pageable);
  }

  public Page<Freelancer> getAllWithFilter(String q, Pageable pageable) {
    return repo
        .findByNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrPhoneNumContainingOrLocationContainingIgnoreCase(
            q, q, q, q, pageable);
  }

  public List<Freelancer> getMany(List<Long> ids) {
    return repo.findByIdIn(ids);
  }

  public Optional<Freelancer> getOne(long id) {
    return repo.findById(id);
  }

  public Freelancer create(Freelancer freelancer) {
    return repo.save(freelancer);
  }

  public Freelancer update(Freelancer freelancer) {
    return repo.save(freelancer);
  }

  public void delete(Freelancer freelancer) {
    repo.delete(freelancer);
  }
}
