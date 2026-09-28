package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Brand;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.ProformaInvoice;
import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.StoreType;
import com.adjectus.silver.entity.Variable;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.repository.AuditRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {
  private final AdminSeeder adminSeeder;
  private final ProformaSeeder proformaSeeder;
  private final CompletedSeeder completedSeeder;
  private final CitySeeder citySeeder;
  private final ClientSeeder clientSeeder;
  private final BrandSeeder brandSeeder;
  private final CancelledSeeder cancelledSeeder;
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
  private final AuditRepository auditRepo;

  @Transactional
  @Override
  public void run(String... args) {
    if (auditRepo.count() == 0) {
      adminSeeder.seed();
      List<City> cities = citySeeder.seed();
      List<Completed> completeds = completedSeeder.seed(2000);
      List<Cancelled> cancelleds = cancelledSeeder.seed(9);
      List<Vendor> vendors = vendorSeeder.seed(25);
      List<Variable> variables = variableSeeder.seed(vendors);
      List<Employee> employees = employeeSeeder.seed(300, cities);
      List<ProjectManager> projectMgrs = projectMgrSeeder.seed(5);
      List<ProformaInvoice> proformas = proformaSeeder.seed(projectMgrs);
      List<Client> clients = clientSeeder.seed(25);
      List<Brand> brands = brandSeeder.seed(clients);
      List<StoreType> storeTypes = storeTypeSeeder.seed();
      List<Store> stores = storeSeeder.seed(500, cities, brands, storeTypes);
      List<Audit> audits = auditSeeder.seed(completeds, cancelleds, vendors, proformas, stores);
      assignedVarSeeder.seed(audits, variables);
      assignedEmpSeeder.seed(audits, employees);
      List<Audit> completedAudits =
          audits.stream().filter(a -> a.getCompleted() != null).toList();
      billingSeeder.seed(completedAudits, employees);
    }
  }
}
