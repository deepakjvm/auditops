package com.adjectus.silver;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class SecurityTest {
  @Test
  public void testBcrypt() {
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    String hash = encoder.encode("password");
    System.out.println("BCRYPT_HASH_FOR_PASSWORD=" + hash);
    assertTrue(encoder.matches("password", hash));
  }
}
