package com.adjectus.auditops.config.seed;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.audit.AuditRepository;
import com.adjectus.auditops.audit.Cancelled;
import com.adjectus.auditops.audit.Completed;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.brand.Brand;
import com.adjectus.auditops.city.City;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.employee.Employee;
import com.adjectus.auditops.freelancer.Freelancer;
import com.adjectus.auditops.proforma.ProformaInvoice;
import com.adjectus.auditops.store.Store;
import com.adjectus.auditops.store.StoreType;
import com.adjectus.auditops.vendor.Variable;
import com.adjectus.auditops.vendor.Vendor;

@Component
@Profile({"prod", "!dev"})
@RequiredArgsConstructor
public class ProdDataSeeder implements CommandLineRunner {
  private final AdminSeeder adminSeeder;
  private final ProformaSeeder proformaSeeder;
  private final CompletedSeeder completedSeeder;
  private final CitySeeder citySeeder;
  private final ClientSeeder clientSeeder;
  private final BrandSeeder brandSeeder;
  private final CancelledSeeder cancelledSeeder;
  private final FreelancerSeeder freelancerSeeder;
  private final AssignedFreelancerSeeder assignedFreelancerSeeder;
  private final EmployeeSeeder employeeSeeder;
  private final VendorSeeder vendorSeeder;
  private final VariableSeeder variableSeeder;
  private final ProjectMgrSeeder projectMgrSeeder;
  private final StoreTypeSeeder storeTypeSeeder;
  private final StoreSeeder storeSeeder;
  private final AuditSeeder auditSeeder;
  private final AssignedVarSeeder assignedVarSeeder;
  private final AssignedEmpSeeder assignedEmpSeeder;
  private final BillingSeeder billingSeeder;
  private final NotificationSeeder notificationSeeder;
  private final AuditRepository auditRepo;

  @Transactional
  @Override
  public void run(String... args) {
    if (auditRepo.count() == 0) {
      seed();
    }
  }

  @Transactional
  public void seed() {
    adminSeeder.seed();
    List<City> cities = citySeeder.seed();
    List<Completed> completeds = completedSeeder.seed(2000);
    List<Cancelled> cancelleds = cancelledSeeder.seed(9);
    List<Vendor> vendors = vendorSeeder.seed(25);
    List<Variable> variables = variableSeeder.seed(vendors);
    List<Freelancer> freelancers = freelancerSeeder.seed(50, cities);
    List<Employee> employees = employeeSeeder.seed(300, cities);
    List<ProjectManager> projectMgrs = projectMgrSeeder.seed(5);

    // Exclude test PM "Demo PM 3" so no audits or proformas are assigned to him
    List<ProjectManager> otherPms =
        projectMgrs.stream()
            .filter(
                pm ->
                    !"Demo PM 3".equalsIgnoreCase(pm.getName())
                        && !"pm@adjectus.com".equalsIgnoreCase(pm.getEmail()))
            .toList();

    List<ProformaInvoice> proformas = proformaSeeder.seed(otherPms);
    List<Client> clients = clientSeeder.seed(25);
    List<Brand> brands = brandSeeder.seed(clients);
    List<StoreType> storeTypes = storeTypeSeeder.seed();
    List<Store> stores = storeSeeder.seed(500, cities, brands, storeTypes);
    List<Audit> audits = auditSeeder.seed(completeds, cancelleds, vendors, proformas, stores);
    assignedVarSeeder.seed(audits, variables);
    assignedEmpSeeder.seed(audits, employees);
    assignedFreelancerSeeder.seed(audits, freelancers);
    List<Audit> completedAudits =
        audits.stream().filter(a -> a.getCompleted() != null).toList();
    billingSeeder.seed(completedAudits, employees);
    notificationSeeder.seed();
  }
}
