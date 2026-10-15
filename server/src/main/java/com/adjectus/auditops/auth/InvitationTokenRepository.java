package com.adjectus.auditops.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InvitationTokenRepository extends JpaRepository<InvitationToken, Long> {

  Optional<InvitationToken> findByToken(String token);

  Optional<InvitationToken> findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(String email);

  List<InvitationToken> findByEmailIgnoreCase(String email);
}
