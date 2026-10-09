package com.adjectus.auditops.config.seed;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.auth.Admin;
import com.adjectus.auditops.auth.AdminRepository;

@Component
@RequiredArgsConstructor
public class AdminSeeder {
  private final AdminRepository adminRepo;
  private final PasswordEncoder passwordEncoder;

  public List<Admin> seed() {
    String defaultPassword = passwordEncoder.encode("password");

    Admin admin = new Admin();
    admin.setName("Demo Business Head 1");
    admin.setEmail("admin@adjectus.com");
    admin.setPassword(defaultPassword);
    admin.setRole("ROLE_ADMIN");

    return adminRepo.saveAll(List.of(admin));
  }
}
