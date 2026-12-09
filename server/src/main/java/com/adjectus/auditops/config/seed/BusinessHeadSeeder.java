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
        SeedEmployeesLoader.load().businessHeads().stream()
            .map(
                bh ->
                    createBusinessHead(
                        bh.name(), bh.employeeCode(), bh.phoneNum(), bh.email()))
            .toList();
    if (businessHeads.isEmpty()) {
      return List.of();
    }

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
    return businessHead;
  }
}
