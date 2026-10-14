package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;

@Component
public class InternalAuditorSeeder {
  private final InternalAuditorRepository internalAuditorRepo;
  private final PasswordEncoder passwordEncoder;

  public InternalAuditorSeeder(
      InternalAuditorRepository internalAuditorRepository, PasswordEncoder passwordEncoder) {
    this.internalAuditorRepo = internalAuditorRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public List<InternalAuditor> seed(int count) {
    String defaultPassword = passwordEncoder.encode("password");

    List<InternalAuditor> internalAuditors = new ArrayList<>(List.of(
        createInternalAuditor("Demo Auditor 1", "EMP0021", "9000000021", "auditor1@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 2", "EMP0022", "9000000022", "auditor2@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 3", "EMP0023", "9000000023", "auditor3@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 4", "EMP0024", "9000000024", "auditor4@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 5", "EMP0025", "9000000025", "auditor5@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 6", "EMP0026", "9000000026", "auditor6@example.com", defaultPassword, "Mumbai"),
        createInternalAuditor("Demo Auditor 7", "EMP0027", "9000000027", "auditor7@example.com", defaultPassword, "Hyderabad"),
        createInternalAuditor("Demo Auditor 8", "EMP0028", "9000000028", "auditor8@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 9", "EMP0029", "9000000029", "auditor9@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 10", "EMP0030", "9000000030", "auditor10@example.com", defaultPassword, "Bihar"),
        createInternalAuditor("Demo Auditor 8", "EMP0036", "9000000028", "auditor8b@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 11", "EMP0031", "9000000031", "auditor11@example.com", defaultPassword, "Delhi NCR"),
        createInternalAuditor("Demo Auditor 12", "EMP0032", "9000000032", "auditor12@example.com", defaultPassword, "Gurugram"),
        createInternalAuditor("Demo Auditor 13", "EMP0033", "9000000033", "auditor13@example.com", defaultPassword, "Kolkata"),
        createInternalAuditor("Demo Auditor 15", "EMP0035", "9000000035", "auditor15@example.com", defaultPassword, "Mumbai")
    ));

    return internalAuditorRepo.saveAll(internalAuditors);
  }

  private InternalAuditor createInternalAuditor(
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String password,
      String location) {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName(name);
    auditor.setEmployeeCode(employeeCode);
    auditor.setPhoneNum(phoneNum);
    auditor.setEmail(email);
    auditor.setPassword(password);
    auditor.setRole("ROLE_AUDITOR");
    auditor.setLocation(location);
    return auditor;
  }
}
