package pe.incubadora.backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import pe.incubadora.backend.entities.BloqueoAgendaEntity;
import pe.incubadora.backend.entities.CitaEntity;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Repository
public interface BloqueoAgendaRepository extends JpaRepository<BloqueoAgendaEntity, Long>, JpaSpecificationExecutor<BloqueoAgendaEntity> {

    @Query(
        "SELECT b FROM BloqueoAgendaEntity b WHERE b.doctor.id = :doctorId " +
        "AND b.fecha = :fecha AND b.horaInicio < :finNueva AND b.horaFin > :inicioNueva")
    List<BloqueoAgendaEntity> findBloqueosEnRango(Long doctorId, LocalDate fecha, LocalTime finNueva, LocalTime inicioNueva);
}
