package com.adjectus.silver.config.seed;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.Audit;
import com.adjectus.silver.entity.Completed;
import com.adjectus.silver.entity.Cancelled;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Client;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.entity.ProjectManager;
import com.adjectus.silver.entity.Store;
import com.adjectus.silver.entity.Vendor;
import com.adjectus.silver.entity.Variable;

@Component
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true")
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {
  private final CompletedSeeder completedSeeder;
  private final CitySeeder citySeeder;
  private final ClientSeeder clientSeeder;
  private final CancelledSeeder cancelledSeeder;
  private final EmployeeSeeder employeeSeeder;
  private final VendorSeeder vendorSeeder;
  private final VariableSeeder variableSeeder;
  private final ProjectMgrSeeder projectMgrSeeder;
  private final StoreSeeder storeSeeder;
  private final AuditSeeder auditSeeder;
  private final AssignedVarSeeder assignedVarSeeder;
  private final AssignedEmpSeeder assignedEmpSeeder;
  private final AuditMgrSeeder auditMgrSeeder;

  public DevDataSeeder(
      CompletedSeeder completedSeeder,
      CancelledSeeder cancelledSeeder,
      VendorSeeder vendorSeeder,
      VariableSeeder variableSeeder,
      EmployeeSeeder employeeSeeder,
      ProjectMgrSeeder projectMgrSeeder,
      CitySeeder citySeeder,
      ClientSeeder clientSeeder,
      StoreSeeder storeSeeder,
      AuditSeeder auditSeeder,
      AssignedVarSeeder assignedVarSeeder,
      AssignedEmpSeeder assignedEmpSeeder,
      AuditMgrSeeder auditMgrSeeder) {
    this.completedSeeder = completedSeeder;
    this.cancelledSeeder = cancelledSeeder;
    this.vendorSeeder = vendorSeeder;
    this.variableSeeder = variableSeeder;
    this.employeeSeeder = employeeSeeder;
    this.projectMgrSeeder = projectMgrSeeder;
    this.citySeeder = citySeeder;
    this.clientSeeder = clientSeeder;
    this.storeSeeder = storeSeeder;
    this.auditSeeder = auditSeeder;
    this.assignedVarSeeder = assignedVarSeeder;
    this.assignedEmpSeeder = assignedEmpSeeder;
    this.auditMgrSeeder = auditMgrSeeder;
  }

  @Override
  public void run(String... args) {
    List<Completed> completeds = completedSeeder.seed(125);
    List<Cancelled> cancelleds = cancelledSeeder.seed(10);
    List<Vendor> vendors = vendorSeeder.seed(25);
    List<Variable> variables = variableSeeder.seed(vendors, 30);
    List<Employee> employees = employeeSeeder.seed(300);
    List<ProjectManager> projectMgrs = projectMgrSeeder.seed(5);
    List<City> cities = citySeeder.seed();
    List<Client> clients = clientSeeder.seed(50);
    List<Store> stores = storeSeeder.seed(500);
    List<Audit> audits = auditSeeder.seed(500, completeds, cancelleds, vendors, cities, clients, stores);
    assignedVarSeeder.seed(audits, variables);
    assignedEmpSeeder.seed(audits, employees);
    auditMgrSeeder.seed(projectMgrs, audits);
  }
}
