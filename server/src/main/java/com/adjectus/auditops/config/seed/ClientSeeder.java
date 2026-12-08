package com.adjectus.auditops.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.auth.ProjectManager;
import com.adjectus.auditops.client.Client;
import com.adjectus.auditops.client.ClientRepository;

@Component
public class ClientSeeder {
  private final ClientRepository clientRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(7));
  private final Faker fakerWithoutLocale = new Faker(new Random(7));

  public ClientSeeder(ClientRepository clientRepository) {
    this.clientRepo = clientRepository;
  }

  public List<Client> seed(int count) {
    return seed(count, java.util.Collections.emptyList());
  }

  public List<Client> seed(int count, List<ProjectManager> projectManagers) {
    List<Client> clients = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      Client client = new Client();
      client.setName(fakerWithoutLocale.company().name());
      client.setRegionalBizMgr(faker.name().fullName());
      client.setRbmNum(faker.phoneNumber().phoneNumber());
      if (projectManagers != null && !projectManagers.isEmpty()) {
        client.setCreatedByPm(projectManagers.get(i % projectManagers.size()));
      }
      clients.add(client);
    }
    return clientRepo.saveAll(clients);
  }
}
