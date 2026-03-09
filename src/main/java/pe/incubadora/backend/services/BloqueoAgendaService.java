package pe.incubadora.backend.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.dtos.BloqueoDTO;
import pe.incubadora.backend.dtos.CitaDTO;
import pe.incubadora.backend.entities.*;
import pe.incubadora.backend.repositories.*;
import pe.incubadora.backend.utils.CrearBloqueoResult;
import pe.incubadora.backend.utils.EliminarBloqueoResult;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class BloqueoAgendaService {

    @Autowired
    private BloqueoAgendaRepository bloqueoAgendaRepository;
    @Autowired
    private BloqueoSlotRepository bloqueoSlotRepository;
    @Autowired
    private CitaRepository citaRepository;
    @Autowired
    private CitaSlotRepository citaSlotRepository;
    @Autowired
    private DoctorRepository doctorRepository;

    @Transactional
    public CrearBloqueoResult crearBloqueo(BloqueoDTO bloqueoDTO) {

        if (!doctorRepository.existsById(bloqueoDTO.getDoctorId())) {
            return CrearBloqueoResult.DOCTOR_NOT_FOUND;
        }

        LocalDate fecha = LocalDate.parse(bloqueoDTO.getFecha());
        LocalTime horaInicio = LocalTime.parse(bloqueoDTO.getHoraInicio());
        LocalTime horaFin = LocalTime.parse(bloqueoDTO.getHoraFin());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities()
            .stream()
            .map(GrantedAuthority::getAuthority)
            .toList();

        List<CitaEntity> citas = citaRepository
            .findByFechaAndDoctorIdAndEstado(fecha, bloqueoDTO.getDoctorId());

        List<CitaEntity> citasAfectadas = new ArrayList<>();

        for (CitaEntity cita : citas) {

            LocalTime citaInicio = cita.getHoraInicio();
            LocalTime citaFin = citaInicio.plusMinutes(cita.getDuracionMin());

            if (horaInicio.isBefore(citaFin) && horaFin.isAfter(citaInicio)) {
                citasAfectadas.add(cita);
            }
        }

        List<CitaEntity> citasCancelables = new ArrayList<>();

        for (CitaEntity cita : citasAfectadas) {

            if ("EN_ATENCION".equals(cita.getEstado())) {
                return CrearBloqueoResult.CITA_EN_ATENCION;
            }

            if ("SOLICITADA".equals(cita.getEstado()) ||
                "CONFIRMADA".equals(cita.getEstado())) {

                citasCancelables.add(cita);
            }
        }

        if (!citasCancelables.isEmpty()) {

            if (!Boolean.TRUE.equals(bloqueoDTO.getForce())) {
                return CrearBloqueoResult.CITA_CONFLICT;
            }

            if (!roles.contains("ROLE_ADMIN")) {
                return CrearBloqueoResult.CITA_CONFLICT;
            }

            for (CitaEntity cita : citasCancelables) {
                cita.setEstado("CANCELADA");
                cita.setNota("Cancelada automáticamente por bloqueo de agenda");
                citaSlotRepository.deleteByCitaId(cita.getId());
            }

            citaRepository.saveAll(citasCancelables);
        }

        List<LocalTime> slots = calcularSlots(horaInicio, horaFin);

        BloqueoAgendaEntity bloqueo = new BloqueoAgendaEntity();
        bloqueo.setDoctor(new DoctorEntity(bloqueoDTO.getDoctorId()));
        bloqueo.setFecha(fecha);
        bloqueo.setHoraInicio(horaInicio);
        bloqueo.setHoraFin(horaFin);
        bloqueo.setMotivo(bloqueoDTO.getMotivo());

        bloqueoAgendaRepository.save(bloqueo);

        List<BloqueoSlotEntity> bloqueoSlots = new ArrayList<>();

        for (LocalTime slot : slots) {
            BloqueoSlotEntity bloqueoSlot = new BloqueoSlotEntity();
            bloqueoSlot.setDoctor(bloqueo.getDoctor());
            bloqueoSlot.setFecha(fecha);
            bloqueoSlot.setHoraSlot(slot);
            bloqueoSlot.setBloqueo(bloqueo);

            bloqueoSlots.add(bloqueoSlot);
        }

        bloqueoSlotRepository.saveAll(bloqueoSlots);

        return CrearBloqueoResult.CREATED;
    }

    public Page<BloqueoAgendaEntity> getBloqueosConFiltros(Long doctorId, LocalDate fechaDesde, LocalDate fechaHasta, int page) {

        Specification<BloqueoAgendaEntity> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (doctorId != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("doctor").get("id"), doctorId));
        }
        if (fechaDesde != null) {
            spec = spec.and((root, _, cb) -> cb.greaterThanOrEqualTo(root.get("fecha"), fechaDesde));
        }
        if (fechaHasta != null) {
            spec = spec.and((root, _, cb) -> cb.lessThanOrEqualTo(root.get("fecha"), fechaHasta));
        }

        Pageable pageable = PageRequest.of(page, 10);

        return bloqueoAgendaRepository.findAll(spec, pageable);
    }

    public EliminarBloqueoResult EliminarBloqueo(Long bloqueoId){
        BloqueoAgendaEntity bloqueo = bloqueoAgendaRepository.findById(bloqueoId).orElse(null);
        if (bloqueo == null){
            return EliminarBloqueoResult.BLOQUEO_NOT_FOUND;
        }
        bloqueoSlotRepository.deleteByBloqueoId(bloqueo.getId());
        bloqueoAgendaRepository.deleteById(bloqueo.getId());
        return EliminarBloqueoResult.DELETED;
    }

    public List<LocalTime> calcularSlots(LocalTime inicio, LocalTime fin) {

        List<LocalTime> slots = new ArrayList<>();

        LocalTime actual = inicio;

        while (actual.isBefore(fin)) {
            slots.add(actual);
            actual = actual.plusMinutes(5);
        }

        return slots;
    }
}
