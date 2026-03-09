package pe.incubadora.backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import pe.incubadora.backend.entities.CitaEntity;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;


@Repository
public interface CitaRepository extends JpaRepository<CitaEntity, Long>, JpaSpecificationExecutor<CitaEntity> {

    @Query(
        "SELECT c FROM CitaEntity c WHERE c.fecha = :fecha AND c.doctor.id = :doctorId " +
        "AND (c.estado = 'SOLICITADA' OR c.estado = 'CONFIRMADA' OR c.estado = 'EN_ATENCION')")
    List<CitaEntity> findByFechaAndDoctorIdAndEstado(LocalDate fecha, Long doctorId);

    @Query(
        "SELECT c FROM CitaEntity c WHERE (c.estado = 'CONFIRMADA' OR c.estado = 'SOLICITADA') " +
        "AND c.fecha = :fecha AND c.horaInicio < :horaLimite")
    List<CitaEntity> findCitasParaNoAsistio(LocalDate fecha, LocalTime horaLimite);
}
