package com.medicareplus.repository;

import com.medicareplus.model.Medicine;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MedicineRepository extends JpaRepository<Medicine, String> {

    List<Medicine> findAllByOrderByNameAsc();

    // Takes stock away ONLY if enough is left. Returns 1 if it worked, 0 if not.
    @Modifying
    @Query("update Medicine m set m.stock = m.stock - :qty where m.id = :id and m.stock >= :qty")
    int decreaseStock(@Param("id") String id, @Param("qty") int qty);

    // Puts stock back (when an order is cancelled)
    @Modifying
    @Query("update Medicine m set m.stock = m.stock + :qty where m.id = :id")
    int increaseStock(@Param("id") String id, @Param("qty") int qty);
}
