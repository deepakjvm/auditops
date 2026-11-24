package com.adjectus.auditops.freelancer;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface FreelancerRepository
    extends JpaRepository<Freelancer, Long>, JpaSpecificationExecutor<Freelancer> {
  List<Freelancer> findByIdIn(List<Long> ids);

  Optional<Freelancer> findByEmail(String email);

  Optional<Freelancer> findByNameIgnoreCase(String name);

  Optional<Freelancer> findFirstByNameIgnoreCase(String name);

  Page<Freelancer>
      findByNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrPhoneNumContainingOrLocationContainingIgnoreCase(
          String name, String email, String phone, String location, Pageable pageable);
}
