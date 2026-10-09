package com.adjectus.auditops.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SecurityTest {
  @Test
  public void testBcrypt() {
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    String hash = encoder.encode("password");
    System.out.println("BCRYPT_HASH_FOR_PASSWORD=" + hash);
    assertTrue(encoder.matches("password", hash));
  }
}
