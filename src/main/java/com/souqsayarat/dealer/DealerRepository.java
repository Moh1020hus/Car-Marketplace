package com.souqsayarat.dealer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DealerRepository extends JpaRepository<Dealer, Long> {

    Optional<Dealer> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
