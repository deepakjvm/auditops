package com.adjectus.auditops;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class AuditOpsApplication {
  public static void main(String[] args) {
    SpringApplication.run(AuditOpsApplication.class, args);
  }
}
