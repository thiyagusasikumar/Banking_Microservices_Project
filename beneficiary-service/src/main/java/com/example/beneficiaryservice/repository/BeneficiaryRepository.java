package com.example.beneficiaryservice.repository;


import com.example.beneficiaryservice.entity.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {
    Optional<Beneficiary> findByIdAndCustomerId(Long id, UUID customerId);
}
