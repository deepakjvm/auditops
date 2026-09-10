package com.adjectus.silver.config.seed;

import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.EmployeeRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;

@Component
public class EmployeeSeeder {
  private final EmployeeRepository employeeRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(4));

  public EmployeeSeeder(EmployeeRepository employeeRepository) {
    this.employeeRepo = employeeRepository;
  }

  public List<Employee> seed(int count) {
    List<Employee> employees = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      Employee employee = new Employee();
      employee.setName(faker.name().fullName());
      employee.setPhoneNum(faker.phoneNumber().phoneNumber());
      employees.add(employee);
    }
    return employeeRepo.saveAll(employees);
  }
}
