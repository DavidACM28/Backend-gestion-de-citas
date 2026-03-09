package pe.incubadora.backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.entities.BloqueoSlotEntity;

@Repository
public interface BloqueoSlotRepository extends JpaRepository<BloqueoSlotEntity, Long> {

    @Modifying
    @Transactional
    @Query("DELETE FROM BloqueoSlotEntity b WHERE b.bloqueo.id = :bloqueoId")
    void deleteByBloqueoId(Long bloqueoId);
}
