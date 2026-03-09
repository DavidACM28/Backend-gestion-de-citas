package pe.incubadora.backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import pe.incubadora.backend.entities.ListaEsperaEntity;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface ListaEsperaRepository extends JpaRepository<ListaEsperaEntity, Long>, JpaSpecificationExecutor<ListaEsperaEntity> {

    boolean existsByPacienteIdAndDoctorIdAndFechaAndEstado(Long paciente_id, Long doctor_id, LocalDate fecha, String estado);
    List<ListaEsperaEntity> findByFechaAndDoctorId(LocalDate fecha, Long doctor_id);
    List<ListaEsperaEntity> findByFechaAndDoctorIdAndEstadoOrderByPrioridadAsc(LocalDate fecha, Long doctor_id, String estado);

    List<ListaEsperaEntity> findByFechaAndDoctorIdAndEstadoAndPrioridadGreaterThan(LocalDate fecha, Long doctor_id, String estado, Integer prioridad);
}
