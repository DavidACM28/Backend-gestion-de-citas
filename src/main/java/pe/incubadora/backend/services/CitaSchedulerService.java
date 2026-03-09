package pe.incubadora.backend.services;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.entities.CitaEntity;
import pe.incubadora.backend.repositories.CitaRepository;
import pe.incubadora.backend.repositories.CitaSlotRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CitaSchedulerService {
    private final CitaRepository citaRepository;
    private final CitaSlotRepository citaSlotRepository;

    private static final int TOLERANCIA_MINUTOS = 10;

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void marcarCitasNoAsistidas() {

        LocalDate hoy = LocalDate.now();
        LocalTime horaLimite = LocalTime.now().minusMinutes(TOLERANCIA_MINUTOS);

        List<CitaEntity> citas = citaRepository.findCitasParaNoAsistio(hoy, horaLimite);
        for (CitaEntity cita : citas) {
            cita.setEstado("NO_ASISTIÓ");
            citaSlotRepository.deleteByCitaId(cita.getId());
        }
    }
}
