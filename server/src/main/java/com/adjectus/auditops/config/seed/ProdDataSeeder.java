package com.adjectus.auditops.config.seed;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.adjectus.auditops.auth.ProjectMgrRepository;

@Component
@Profile({"prod", "!dev"})
@RequiredArgsConstructor
public class ProdDataSeeder implements CommandLineRunner {
  private final BusinessHeadSeeder businessHeadSeeder;
  private final CitySeeder citySeeder;
  private final StoreTypeSeeder storeTypeSeeder;
  private final InternalAuditorSeeder internalAuditorSeeder;
  private final ProjectMgrSeeder projectMgrSeeder;
  private final ProjectMgrRepository projectMgrRepo;

  @Transactional
  @Override
  public void run(String... args) {
    businessHeadSeeder.seed();

    if (projectMgrRepo.count() != 0) {
      projectMgrSeeder.seed();
      return;
    }

    citySeeder.seed();
    storeTypeSeeder.seed();
    internalAuditorSeeder.seed(15);
    projectMgrSeeder.seed();
  }
}
