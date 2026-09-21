package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Admin;
import com.adjectus.silver.repository.AdminRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminSeeder {
  private final AdminRepository adminRepo;
  private final PasswordEncoder passwordEncoder;

  public List<Admin> seed() {
    String defaultPassword = passwordEncoder.encode("password");

    Admin admin = new Admin();
    admin.setName("Admin");
    admin.setEmail("admin@adjectus.com");
    admin.setPassword(defaultPassword);
    admin.setRole("ROLE_ADMIN");

    return adminRepo.saveAll(List.of(admin));
  }
}
