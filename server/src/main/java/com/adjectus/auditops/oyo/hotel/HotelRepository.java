package com.adjectus.auditops.oyo.hotel;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HotelRepository extends JpaRepository<Hotel, Long> {
  Optional<Hotel> findByCode(String code);
  Optional<Hotel> findByExternalAccessToken(String externalAccessToken);
}
