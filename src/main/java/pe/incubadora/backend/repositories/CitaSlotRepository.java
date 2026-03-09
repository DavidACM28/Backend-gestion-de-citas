package pe.incubadora.backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.entities.CitaSlotEntity;

import java.util.List;

@Repository
public interface CitaSlotRepository extends JpaRepository<CitaSlotEntity, Long> {
    List<CitaSlotEntity> findByCitaId(Long citaId);

    @Modifying
    @Transactional
    @Query("DELETE FROM CitaSlotEntity c WHERE c.cita.id = :citaId")
    void deleteByCitaId(Long citaId);
}
