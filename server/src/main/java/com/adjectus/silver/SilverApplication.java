package com.adjectus.silver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class SilverApplication {
  public static void main(String[] args) {
    SpringApplication.run(SilverApplication.class, args);
  }
}
