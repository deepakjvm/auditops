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
    List<InternalAuditor> internalAuditors = new ArrayList<>(List.of(
        createInternalAuditor("Demo Auditor 1", "EMP0021", "9000000021", "auditor1@example.com", null, "Delhi NCR", false),
        createInternalAuditor("Demo Auditor 2", "EMP0022", "9000000022", "auditor2@example.com", null, "Delhi NCR", true),
        createInternalAuditor("Demo Auditor 3", "EMP0023", "9000000023", "auditor3@example.com", null, "Delhi NCR", false),
        createInternalAuditor("Demo Auditor 4", "EMP0024", "9000000024", "auditor4@example.com", null, "Delhi NCR", true),
        createInternalAuditor("Demo Auditor 5", "EMP0025", "9000000025", "auditor5@example.com", null, "Delhi NCR", false),
        createInternalAuditor("Demo Auditor 6", "EMP0026", "9000000026", "auditor6@example.com", null, "Mumbai", true),
        createInternalAuditor("Demo Auditor 7", "EMP0027", "9000000027", "auditor7@example.com", null, "Hyderabad", false),
        createInternalAuditor("Demo Auditor 8", "EMP0028", "9000000028", "auditor8@example.com", null, "Delhi NCR", true),
        createInternalAuditor("Demo Auditor 9", "EMP0029", "9000000029", "auditor9@example.com", null, "Delhi NCR", false),
        createInternalAuditor("Demo Auditor 10", "EMP0030", "9000000030", "auditor10@example.com", null, "Bihar", true),
        createInternalAuditor("Demo Auditor 11", "EMP0031", "9000000031", "auditor11@example.com", null, "Delhi NCR", false),
        createInternalAuditor("Demo Auditor 12", "EMP0032", "9000000032", "auditor12@example.com", null, "Gurugram", true),
        createInternalAuditor("Demo Auditor 13", "EMP0033", "9000000033", "auditor13@example.com", null, "Kolkata", false),
        createInternalAuditor("Demo Auditor 15", "EMP0035", "9000000035", "auditor15@example.com", null, "Mumbai", true),
        createInternalAuditor("Demo Auditor 14", "EMP0034", "9000000034", "auditor14@example.com", null, "Kerala", false)
    ));

    return internalAuditorRepo.saveAll(internalAuditors);
  }

  public List<InternalAuditor> seedFake(int count) {
    String defaultPassword = passwordEncoder.encode("password");
    List<InternalAuditor> fakeAuditors = new ArrayList<>(List.of(
        createInternalAuditor("Aarav Sharma", "ADJ8001", "9811010001", "aarav.s@adjectus.com", defaultPassword, "Delhi NCR", false),
        createInternalAuditor("Aditi Rao", "ADJ8002", "9811010002", "aditi.r@adjectus.com", defaultPassword, "Delhi NCR", true),
        createInternalAuditor("Bhavya Joshi", "ADJ8003", "9811010003", "bhavya.j@adjectus.com", defaultPassword, "Delhi NCR", false),
        createInternalAuditor("Chetan Mehta", "ADJ8004", "9811010004", "chetan.m@adjectus.com", defaultPassword, "Delhi NCR", true),
        createInternalAuditor("Divya Nair", "ADJ8005", "9811010005", "divya.n@adjectus.com", defaultPassword, "Mumbai", false),
        createInternalAuditor("Eshwar Reddy", "ADJ8006", "9811010006", "eshwar.r@adjectus.com", defaultPassword, "Hyderabad", true),
        createInternalAuditor("Farhan Akhtar", "ADJ8007", "9811010007", "farhan.a@adjectus.com", defaultPassword, "Delhi NCR", false),
        createInternalAuditor("Geeta Phogat", "ADJ8008", "9811010008", "geeta.p@adjectus.com", defaultPassword, "Delhi NCR", true),
        createInternalAuditor("Harish Iyer", "ADJ8009", "9811010009", "harish.i@adjectus.com", defaultPassword, "Bengaluru", false),
        createInternalAuditor("Ishaan Verma", "ADJ8010", "9811010010", "ishaan.v@adjectus.com", defaultPassword, "Delhi NCR", true),
        createInternalAuditor("Jaya Bachchan", "ADJ8011", "9811010011", "jaya.b@adjectus.com", defaultPassword, "Delhi NCR", false),
        createInternalAuditor("Kavita Seth", "ADJ8012", "9811010012", "kavita.s@adjectus.com", defaultPassword, "Delhi NCR", true),
        createInternalAuditor("Lalit Modi", "ADJ8013", "9811010013", "lalit.m@adjectus.com", defaultPassword, "Kolkata", false),
        createInternalAuditor("Mohit Chauhan", "ADJ8014", "9811010014", "mohit.c@adjectus.com", defaultPassword, "Mumbai", true)
    ));

    return internalAuditorRepo.saveAll(fakeAuditors.subList(0, Math.min(count, fakeAuditors.size())));
  }

  private InternalAuditor createInternalAuditor(
      String name,
      String employeeCode,
      String phoneNum,
      String email,
      String password,
      String location,
      boolean isOyo) {
    InternalAuditor auditor = new InternalAuditor();
    auditor.setName(name);
    auditor.setEmployeeCode(employeeCode);
    auditor.setPhoneNum(phoneNum);
    auditor.setEmail(email);
    auditor.setPassword(password);
    auditor.setRole("ROLE_AUDITOR");
    auditor.setLocation(location);
    auditor.setIsOyo(isOyo);
    return auditor;
  }
}
