package com.adjectus.silver.config.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import net.datafaker.Faker;

import com.adjectus.silver.entity.Client;
import com.adjectus.silver.repository.ClientRepository;

import org.springframework.stereotype.Component;

@Component
public class ClientSeeder {
  private final ClientRepository clientRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(1));
  private final Faker fakerWithoutLocale = new Faker(new Random(0));

  public ClientSeeder(ClientRepository clientRepository) {
    this.clientRepo = clientRepository;
  }

  public List<Client> seed(int count) {
    List<Client> clients = new ArrayList<>();

    for (int i = 0; i < count; i++) {
      Client client = new Client();
      client.setName(fakerWithoutLocale.company().name());
      client.setRegionalBizMgr(faker.name().fullName());
      client.setRbmNum(faker.phoneNumber().phoneNumber());

      clients.add(client);
    }

    return clientRepo.saveAll(clients);
  }
}
