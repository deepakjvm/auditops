package com.adjectus.auditops.config.seed;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.BusinessHeadRepository;

@Component
@RequiredArgsConstructor
public class BusinessHeadSeeder {
  private final BusinessHeadRepository businessHeadRepo;
  private final PasswordEncoder passwordEncoder;

  public List<BusinessHead> seed() {
    BusinessHead businessHead = new BusinessHead();
    businessHead.setName("Demo Business Head 1");
    businessHead.setEmployeeCode("EMP0001");
    businessHead.setPhoneNum("9000000001");
    businessHead.setEmail("bh1@example.com");
    businessHead.setPassword(null);
    businessHead.setRole("ROLE_BUSINESS_HEAD");

    return businessHeadRepo.saveAll(List.of(businessHead));
  }
}
