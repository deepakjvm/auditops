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
    List<BusinessHead> businessHeads =
        List.of(
            createBusinessHead(
                "Demo Business Head 1", "EMP0001", "9000000001", "bh1@example.com"),
            createBusinessHead(
                "Demo Business Head 2", "EMP0002", "9000000002", "bh2@example.com"),
            createBusinessHead(
                "Demo Business Head 3", "EMP0003", "9000000003", "bh3@example.com"));

    List<BusinessHead> toSave =
        businessHeads.stream()
            .map(
                bh ->
                    businessHeadRepo
                        .findByEmailIgnoreCase(bh.getEmail())
                        .map(
                            existing -> {
                              existing.setName(bh.getName());
                              existing.setEmployeeCode(bh.getEmployeeCode());
                              existing.setPhoneNum(bh.getPhoneNum());
                              existing.setRole("ROLE_BUSINESS_HEAD");
                              return existing;
                            })
                        .orElse(bh))
            .toList();

    return businessHeadRepo.saveAll(toSave);
  }

  private BusinessHead createBusinessHead(
      String name, String employeeCode, String phoneNum, String email) {
    BusinessHead businessHead = new BusinessHead();
    businessHead.setName(name);
    businessHead.setEmployeeCode(employeeCode);
    businessHead.setPhoneNum(phoneNum);
    businessHead.setEmail(email);
    businessHead.setPassword(null);
    businessHead.setRole("ROLE_BUSINESS_HEAD");
    return businessHead;
  }
}
