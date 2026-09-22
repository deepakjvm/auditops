package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Address;
import com.adjectus.silver.entity.City;
import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.EmployeeRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class EmployeeSeeder {
  private final EmployeeRepository employeeRepo;
  private final PasswordEncoder passwordEncoder;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(4));

  public EmployeeSeeder(
      EmployeeRepository employeeRepository, PasswordEncoder passwordEncoder) {
    this.employeeRepo = employeeRepository;
    this.passwordEncoder = passwordEncoder;
  }

  public List<Employee> seed(int count) {
    return seed(count, null);
  }

  public List<Employee> seed(int count, List<City> cities) {
    List<Employee> employees = new ArrayList<>();
    String defaultPassword = passwordEncoder.encode("password");

    // Primary demo internal auditor
    Employee primaryEmp = new Employee();
    primaryEmp.setName("Chandravati Malik");
    primaryEmp.setEmail("auditor.emp@adjectus.com");
    primaryEmp.setPassword(defaultPassword);
    primaryEmp.setRole("ROLE_AUDITOR");
    primaryEmp.setPhoneNum("0884 627 2820");
    primaryEmp.setDesignation("L2");
    primaryEmp.setVehicle("Car");
    if (cities != null && !cities.isEmpty()) {
      primaryEmp.setAddress(
          new Address("402, Shanti Kunj, Near Civil Hospital", cities.get(0)));
    }
    employees.add(primaryEmp);

    String[] designations = {"L1", "L2", "L3"};
    String[] vehicles = {"Car", "Bike", "None"};

    for (int i = 1; i < count; i++) {
      Employee employee = new Employee();
      employee.setName(faker.name().fullName());
      employee.setEmail("emp" + (i + 1) + "@adjectus.com");
      employee.setPassword(defaultPassword);
      employee.setRole("ROLE_AUDITOR");
      employee.setPhoneNum(faker.phoneNumber().phoneNumber());
      employee.setDesignation(designations[i % designations.length]);
      employee.setVehicle(vehicles[i % vehicles.length]);
      if (cities != null && !cities.isEmpty()) {
        employee.setAddress(
            new Address(faker.address().fullAddress(), faker.options().nextElement(cities)));
      }
      employees.add(employee);
    }
    return employeeRepo.saveAll(employees);
  }
}
