package com.medicareplus.repository;

import com.medicareplus.model.ConsultMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultMessageRepository extends JpaRepository<ConsultMessage, Long> {

    List<ConsultMessage> findByUserIdAndDoctorIdOrderByIdAsc(Long userId, String doctorId);
}
