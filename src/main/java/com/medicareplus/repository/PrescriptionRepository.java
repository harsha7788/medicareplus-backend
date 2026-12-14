package com.medicareplus.repository;

import com.medicareplus.model.Prescription;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    Optional<Prescription> findByIdAndUserId(Long id, Long userId);
}