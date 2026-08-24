package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.springframework.stereotype.Component;

import com.adjectus.silver.entity.Employee;
import com.adjectus.silver.repository.EmployeeRepository;

import net.datafaker.Faker;

@Component
public class EmployeeSeeder {
  private final EmployeeRepository employeeRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(2));

  public EmployeeSeeder(EmployeeRepository employeeRepository) {
    this.employeeRepo = employeeRepository;
  }

  public List<Employee> seed(int count) {
    List<Employee> employees = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Employee employee = new Employee();
      employee.setName(faker.name().fullName());
      employees.add(employee);
    }

    return employeeRepo.saveAll(employees);
  }
}
