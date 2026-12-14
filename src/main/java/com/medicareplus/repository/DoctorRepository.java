package com.medicareplus.repository;

import com.medicareplus.model.Doctor;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorRepository extends JpaRepository<Doctor, String> {

    List<Doctor> findAllByOrderByIdAsc();
}