package com.adjectus.auditops.config.seed;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.audit.AssignedEmployee;
import com.adjectus.auditops.audit.AssignedEmpRepository;
import com.adjectus.auditops.audit.AssignedVariable;
import com.adjectus.auditops.audit.AssignedVarRepository;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.auth.BusinessHead;
import com.adjectus.auditops.auth.BusinessHeadRepository;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.auth.ProjectMgrRepository;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.internalauditor.InternalAuditor;
import com.adjectus.auditops.internalauditor.InternalAuditorRepository;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.notification.Notification;
import com.adjectus.auditops.notification.NotificationRepository;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.VariableRepository;
import com.adjectus.auditops.vendor.Vendor;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {
  private final ProformaSeeder proformaSeeder;
  private final CompletedSeeder completedSeeder;
  private final CitySeeder citySeeder;
  private final ClientSeeder clientSeeder;
  private final BrandSeeder brandSeeder;
  private final CancelledSeeder cancelledSeeder;
  private final FreelancerSeeder freelancerSeeder;
  private final AssignedFreelancerSeeder assignedFreelancerSeeder;
  private final AssignedEmpSeeder assignedEmpSeeder;
  private final InternalAuditorSeeder internalAuditorSeeder;
  private final VendorSeeder vendorSeeder;
  private final VariableSeeder variableSeeder;
  private final StoreTypeSeeder storeTypeSeeder;
  private final StoreSeeder storeSeeder;
  private final AuditSeeder auditSeeder;
  private final AssignedVarSeeder assignedVarSeeder;

  private final BillingSeeder billingSeeder;
  private final NotificationSeeder notificationSeeder;
  private final AuditRepository auditRepo;
  private final ProjectMgrSeeder projectMgrSeeder;

  private final BusinessHeadRepository businessHeadRepo;
  private final ProjectMgrRepository projectMgrRepo;
  private final InternalAuditorRepository internalAuditorRepo;
  private final VariableRepository variableRepo;
  private final PasswordEncoder passwordEncoder;
  private final AssignedEmpRepository assignedEmpRepo;
  private final AssignedVarRepository assignedVarRepo;
  private final NotificationRepository notificationRepo;

  @Transactional
  @Override
  public void run(String... args) {
    if (auditRepo.count() != 0) {
      return;
    }

    String defaultPassword = passwordEncoder.encode("password");

    // 1. Business Head record for developer (only dev BH is the BH)
    BusinessHead developerBusinessHead = new BusinessHead();
    developerBusinessHead.setName("Deepak Chauhan");
    developerBusinessHead.setEmail("deepak.bh@adjectus.com");
    developerBusinessHead.setPassword(defaultPassword);
    developerBusinessHead.setRole("ROLE_BUSINESS_HEAD");
    businessHeadRepo.save(developerBusinessHead);

    List<City> cities = citySeeder.seed();
    List<Completed> completeds = completedSeeder.seed(2000);
    List<Cancelled> cancelleds = cancelledSeeder.seed(9);
    List<Vendor> vendors = vendorSeeder.seed(25);

    // 2. Vendor Agent record for developer
    Variable developerVar = new Variable();
    developerVar.setName("Deepak Chauhan");
    developerVar.setPhoneNum("9014816328");
    developerVar.setEmail("deepak.var@adjectus.com");
    developerVar.setPassword(defaultPassword);
    developerVar.setRole("ROLE_AUDITOR");
    developerVar.setLocation("Delhi NCR");
    if (!vendors.isEmpty()) {
      developerVar.setVendor(vendors.get(0));
    }
    developerVar = variableRepo.save(developerVar);

    List<Variable> variables = variableSeeder.seed(vendors);
    List<Variable> allVariables = new ArrayList<>();
    allVariables.add(developerVar);
    allVariables.addAll(variables);

    List<Freelancer> freelancers = freelancerSeeder.seed(50, cities);

    // 3. Internal Auditor (Employee) record for developer + 14 fake internal auditors
    InternalAuditor developerEmp = new InternalAuditor();
    developerEmp.setName("Deepak Chauhan");
    developerEmp.setEmployeeCode("ADJ0697");
    developerEmp.setPhoneNum("9014816328");
    developerEmp.setEmail("deepak.emp@adjectus.com");
    developerEmp.setPassword(defaultPassword);
    developerEmp.setRole("ROLE_AUDITOR");
    developerEmp.setLocation("Delhi NCR");
    developerEmp = internalAuditorRepo.save(developerEmp);

    List<InternalAuditor> fakeAuditors = internalAuditorSeeder.seedFake(14);
    List<InternalAuditor> allInternalAuditors = new ArrayList<>();
    allInternalAuditors.add(developerEmp);
    allInternalAuditors.addAll(fakeAuditors);

    // 4. Project Manager record for developer + 3 fake PMs
    ProjectManager developerPm = new ProjectManager();
    developerPm.setName("Deepak Chauhan");
    developerPm.setEmail("deepak.pm@adjectus.com");
    developerPm.setPassword(defaultPassword);
    developerPm.setRole("ROLE_PROJECT_MANAGER");
    developerPm = projectMgrRepo.save(developerPm);

    // 5. Unassigned Project Manager record for manual password setup testing (kept separate)
    ProjectManager manualTestPm = new ProjectManager();
    manualTestPm.setName("Deepak Chauhan");
    manualTestPm.setPhoneNum("9014816328");
    manualTestPm.setEmail("deepak.chauhan@adjectus.com");
    manualTestPm.setPassword(null);
    manualTestPm.setRole("ROLE_PROJECT_MANAGER");
    projectMgrRepo.save(manualTestPm);

    List<ProjectManager> fakePms = projectMgrSeeder.seedFake(3);

    List<ProjectManager> pmsForProformas = new ArrayList<>();
    pmsForProformas.add(developerPm);
    pmsForProformas.addAll(fakePms);

    List<ProformaInvoice> proformas = proformaSeeder.seed(pmsForProformas);
    List<Client> clients = clientSeeder.seed(25);
    List<Brand> brands = brandSeeder.seed(clients);
    List<StoreType> storeTypes = storeTypeSeeder.seed();
    List<Store> stores = storeSeeder.seed(500, cities, brands, storeTypes);
    List<Audit> audits = auditSeeder.seed(completeds, cancelleds, vendors, proformas, stores);

    assignedVarSeeder.seed(audits, allVariables);
    assignedEmpSeeder.seed(audits, allInternalAuditors);
    assignedFreelancerSeeder.seed(audits, freelancers);

    if (audits.size() > 2004) {
      assignedEmpRepo.save(new AssignedEmployee(null, audits.get(10), developerEmp));
      assignedEmpRepo.save(new AssignedEmployee(null, audits.get(2004), developerEmp));
    }

    if (audits.size() > 2003) {
      assignedVarRepo.save(new AssignedVariable(null, audits.get(1), developerVar));
      assignedVarRepo.save(new AssignedVariable(null, audits.get(2003), developerVar));
    }

    List<Audit> completedAudits =
        audits.stream().filter(a -> a.getCompleted() != null).toList();
    billingSeeder.seed(completedAudits, allInternalAuditors);
    notificationSeeder.seed("deepak.pm@adjectus.com");

    Notification pmNotif = new Notification();
    pmNotif.setRecipientRole("ROLE_PROJECT_MANAGER");
    pmNotif.setRecipientEmail("deepak.pm@adjectus.com");
    pmNotif.setTitle("Upcoming Audits Alert");
    pmNotif.setMessage("Audits are scheduled within the next 48 hours. Please verify auditor assignments.");
    pmNotif.setType("WARNING");
    pmNotif.setLink("/audits/scheduled");
    pmNotif.setIsRead(false);
    pmNotif.setCreatedAt(LocalDateTime.now().minusHours(1));
    notificationRepo.save(pmNotif);
  }
}
