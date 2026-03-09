package pe.incubadora.backend.services;


import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.dtos.ActualizarCitaDTO;
import pe.incubadora.backend.dtos.CitaDTO;
import pe.incubadora.backend.entities.*;
import pe.incubadora.backend.repositories.*;
import pe.incubadora.backend.utils.ActualiarCitaResult;
import pe.incubadora.backend.utils.CambiarEstadoCitaResult;
import pe.incubadora.backend.utils.CrearCitaResult;
import pe.incubadora.backend.utils.PromoverCitaResult;

import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class CitaService {

    @Autowired
    private CitaRepository citaRepository;
    @Autowired
    private CitaSlotRepository citaSlotRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private BloqueoAgendaRepository bloqueoAgendaRepository;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private PacienteRepository pacienteRepository;
    @Autowired
    ListaEsperaRepository listaEsperaRepository;

    public Optional<CitaEntity> getById(Long id){
        Optional<CitaEntity> cita = citaRepository.findById(id);
        if(cita.isEmpty()){
            return cita;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        if (roles.contains("ROLE_PACIENTE")) {
            UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
            assert usuario != null;
            if (!Objects.equals(cita.get().getPaciente().getId(), usuario.getPaciente().getId())) {
                cita = Optional.empty();
            }
            return cita;
        }
        return cita;
    }
    public Page<CitaEntity> getCitasConFiltros(
        Long doctorId, Long pacienteId, LocalDate fechaDesde, LocalDate fechaHasta, String estado, int page, int size, String sort) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
        assert usuario != null;

        Specification<CitaEntity> spec = Specification.where((_, _, cb) -> cb.conjunction());

        if (roles.contains("ROLE_PACIENTE")) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("paciente").get("id"), usuario.getPaciente().getId()));
        }
        if (doctorId != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("doctor").get("id"), doctorId));
        }
        if (pacienteId != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("paciente").get("id"), pacienteId));
        }
        if (fechaDesde != null) {
            spec = spec.and((root, _, cb) -> cb.greaterThanOrEqualTo(root.get("fecha"), fechaDesde));
        }
        if (fechaHasta != null) {
            spec = spec.and((root, _, cb) -> cb.lessThanOrEqualTo(root.get("fecha"), fechaHasta));
        }
        if (estado != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("estado"), estado.toUpperCase()));
        }

        Sort.Direction direction = "descending".equalsIgnoreCase(sort) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, "id"));

        return citaRepository.findAll(spec, pageable);
    }

    @Transactional
    public CrearCitaResult crearCita(@NonNull CitaDTO cita) {
        if (!doctorRepository.existsById(cita.getDoctorId())) {
            return CrearCitaResult.DOCTOR_NOT_FOUND;
        }
        if (!pacienteRepository.existsById(cita.getPacienteId())) {
            return CrearCitaResult.PACIENTE_NOT_FOUND;
        }
        LocalTime finCita = LocalTime.parse(cita.getHoraInicio()).plusMinutes(cita.getDuracionMin());
        List<BloqueoAgendaEntity> bloqueos = bloqueoAgendaRepository.findBloqueosEnRango(cita.getDoctorId(),
            LocalDate.parse(cita.getFecha()), finCita, LocalTime.parse(cita.getHoraInicio()));

        if(!bloqueos.isEmpty() ) {
            return CrearCitaResult.BLOQUEO_CONFLICT;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();

        if (roles.contains("ROLE_PACIENTE")) {
            UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
            assert usuario != null;
            if(!Objects.equals(cita.getPacienteId(), usuario.getPaciente().getId())){
                return CrearCitaResult.PACIENTE_INVALIDO;
            }
        }

        List<LocalTime> slots = calcularSlots(LocalTime.parse(cita.getHoraInicio()), cita.getDuracionMin());
        CitaEntity citaEntity = new CitaEntity();
        citaEntity.setDoctor(new DoctorEntity(cita.getDoctorId()));
        citaEntity.setPaciente(new PacienteEntity(cita.getPacienteId()));
        citaEntity.setFecha(LocalDate.parse(cita.getFecha()));
        citaEntity.setHoraInicio(LocalTime.parse(cita.getHoraInicio()));
        citaEntity.setDuracionMin(cita.getDuracionMin());
        citaEntity.setEstado("SOLICITADA");
        citaEntity.setMotivo(cita.getMotivo());
        citaEntity.setNota(cita.getNota());
        citaRepository.save(citaEntity);
        for (LocalTime slot : slots) {
            CitaSlotEntity citaSlot = new CitaSlotEntity();
            citaSlot.setDoctor(citaEntity.getDoctor());
            citaSlot.setFecha(LocalDate.parse(cita.getFecha()));
            citaSlot.setHoraSlot(slot);
            citaSlot.setCita(citaEntity);
            citaSlotRepository.save(citaSlot);
        }
        return CrearCitaResult.CREATED;
    }

    @Transactional
    public ActualiarCitaResult updateCita(ActualizarCitaDTO citaDTO, Long id){

        CitaEntity cita = citaRepository.findById(id).orElse(null);
        if (cita == null){
            return ActualiarCitaResult.CITA_NOT_FOUD;
        }
        if (!cita.getEstado().equals("SOLICITADA")){
            return ActualiarCitaResult.ESTADO_CONFLICT;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();

        if (roles.contains("ROLE_PACIENTE")) {
            UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
            assert usuario != null;
            if(!Objects.equals(cita.getPaciente().getId(), usuario.getPaciente().getId())){
                return ActualiarCitaResult.CITA_NOT_FOUD;
            }
        }
        if (citaDTO.getHoraInicio() != null) {
            cita.setHoraInicio(LocalTime.parse(citaDTO.getHoraInicio()));
        }

        if (citaDTO.getDuracionMin() != null) {
            cita.setDuracionMin(citaDTO.getDuracionMin());
        }

        if (citaDTO.getNota() != null) {
            cita.setNota(citaDTO.getNota());
        }

        if (citaDTO.getFecha() != null) {
            cita.setFecha(LocalDate.parse(citaDTO.getFecha()));
        }

        LocalTime finCita = cita.getHoraInicio().plusMinutes(cita.getDuracionMin());
        List<BloqueoAgendaEntity> bloqueos =
            bloqueoAgendaRepository.findBloqueosEnRango(
                cita.getDoctor().getId(),
                cita.getFecha(),
                cita.getHoraInicio(),
                finCita
            );

        if(!bloqueos.isEmpty()) {
            return ActualiarCitaResult.BLOQUEO_CONFLICT;
        }

        List<CitaSlotEntity> slotsActuales = citaSlotRepository.findByCitaId(cita.getId());

        List<LocalTime> slotsNuevos = calcularSlots(cita.getHoraInicio(), cita.getDuracionMin());

        try {
            citaRepository.save(cita);

            int actuales = slotsActuales.size();
            int nuevos = slotsNuevos.size();

            if(actuales == nuevos) {

                for(int i = 0; i < actuales; i++) {
                    slotsActuales.get(i).setHoraSlot(slotsNuevos.get(i));
                    citaSlotRepository.save(slotsActuales.get(i));
                }
            }
            else if(actuales > nuevos) {

                for(int i = 0; i < nuevos; i++) {
                    slotsActuales.get(i).setHoraSlot(slotsNuevos.get(i));
                    citaSlotRepository.save(slotsActuales.get(i));
                }

                for(int i = nuevos; i < actuales; i++) {
                    citaSlotRepository.delete(slotsActuales.get(i));
                }
            }

            else {
                for(int i = 0; i < actuales; i++) {
                    slotsActuales.get(i).setHoraSlot(slotsNuevos.get(i));
                    citaSlotRepository.save(slotsActuales.get(i));
                }

                for(int i = actuales; i < nuevos; i++) {
                    CitaSlotEntity nuevoSlot = new CitaSlotEntity();
                    nuevoSlot.setDoctor(cita.getDoctor());
                    nuevoSlot.setFecha(cita.getFecha());
                    nuevoSlot.setCita(cita);
                    nuevoSlot.setHoraSlot(slotsNuevos.get(i));
                    citaSlotRepository.save(nuevoSlot);
                }
            }

            return ActualiarCitaResult.OK;

        } catch (DataIntegrityViolationException e){
            return ActualiarCitaResult.CITA_CONFLICT;
        }
    }

    public CambiarEstadoCitaResult confirmarCita(Long id){
        CitaEntity cita  = citaRepository.findById(id).orElse(null);
        if (cita == null) {
            return CambiarEstadoCitaResult.CITA_NOT_FOUND;
        }
        if (!cita.getEstado().equals("SOLICITADA")) {
            return CambiarEstadoCitaResult.ESTADO_INVALIDO;
        }
        cita.setEstado("CONFIRMADA");
        citaRepository.save(cita);
        return CambiarEstadoCitaResult.OK;
    }

    public CambiarEstadoCitaResult iniciarAtencionCita(Long id){
        CitaEntity cita  = citaRepository.findById(id).orElse(null);
        if (cita == null) {
            return CambiarEstadoCitaResult.CITA_NOT_FOUND;
        }if (!cita.getEstado().equals("CONFIRMADA")) {
            return CambiarEstadoCitaResult.ESTADO_INVALIDO;
        }
        cita.setEstado("EN_ATENCION");
        citaRepository.save(cita);
        return CambiarEstadoCitaResult.OK;
    }

    public CambiarEstadoCitaResult finalizarCita(Long id){
        CitaEntity cita  = citaRepository.findById(id).orElse(null);
        if (cita == null) {
            return CambiarEstadoCitaResult.CITA_NOT_FOUND;
        }if (!cita.getEstado().equals("EN_ATENCION")) {
            return CambiarEstadoCitaResult.ESTADO_INVALIDO;
        }
        cita.setEstado("FINALIZADA");
        citaRepository.save(cita);
        return CambiarEstadoCitaResult.OK;
    }

    @Transactional
    public CambiarEstadoCitaResult cancelarCita(Long id){
        CitaEntity cita = citaRepository.findById(id).orElse(null);
        if (cita == null) {
            return CambiarEstadoCitaResult.CITA_NOT_FOUND;
        }
        if (!cita.getEstado().equals("SOLICITADA") && !cita.getEstado().equals("CONFIRMADA")) {
            return CambiarEstadoCitaResult.ESTADO_INVALIDO;
        }
        cita.setEstado("CANCELADA");
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime fechaCita = LocalDateTime.of(cita.getFecha(), cita.getHoraInicio());
        Duration diferencia = Duration.between(ahora, fechaCita);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();

        if (roles.contains("ROLE_ADMIN")) {
            citaSlotRepository.deleteByCitaId(cita.getId());
            citaRepository.save(cita);
            promoverCita(cita);
            return CambiarEstadoCitaResult.OK;
        }

        UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
        assert usuario != null;

        if (!cita.getPaciente().getId().equals(usuario.getPaciente().getId())) {
            return CambiarEstadoCitaResult.PACIENTE_INVALIDO;
        }

        if (diferencia.toMinutes() >= 120){
            citaSlotRepository.deleteByCitaId(cita.getId());
            citaRepository.save(cita);
            promoverCita(cita);
            return CambiarEstadoCitaResult.OK;
        }

        return CambiarEstadoCitaResult.UNPROCESSABLE_CONTENT;
    }

    @Transactional
    public void promoverCita(CitaEntity cita){
        LocalDate fecha = cita.getFecha();
        Long doctorId = cita.getDoctor().getId();
        List<ListaEsperaEntity> lista = listaEsperaRepository.findByFechaAndDoctorIdAndEstadoOrderByPrioridadAsc(fecha, doctorId, "ACTIVA");
        if (lista.isEmpty()) {
            return;
        }
        ListaEsperaEntity primero = lista.getFirst();
        CitaDTO citaDTO = new CitaDTO();
        citaDTO.setDoctorId(doctorId);
        citaDTO.setPacienteId(primero.getPaciente().getId());
        citaDTO.setFecha(cita.getFecha().toString());
        citaDTO.setHoraInicio(cita.getHoraInicio().toString());
        citaDTO.setDuracionMin(cita.getDuracionMin());
        citaDTO.setMotivo("Promovido de lista de espera");
        citaDTO.setNota("");
        CrearCitaResult result = crearCita(citaDTO);

        if(result == CrearCitaResult.CREATED){

            primero.setEstado("ATENDIDA");
            for(int i = 1; i < lista.size(); i++){
                ListaEsperaEntity espera = lista.get(i);
                espera.setPrioridad(i);
            }
            listaEsperaRepository.saveAll(lista);
        }
    }
    public List<LocalTime> calcularSlots(LocalTime inicioCita, int duracionMin) {
        List<LocalTime> slots = new ArrayList<>();
        LocalTime finCita = inicioCita.plusMinutes(duracionMin);
        LocalTime slotActual = LocalTime.of(inicioCita.getHour(), (inicioCita.getMinute() / 15) * 15);

        while (slotActual.isBefore(finCita)) {
            LocalTime finSlot = slotActual.plusMinutes(15);
            if (slotActual.isBefore(finCita) && finSlot.isAfter(inicioCita)) {
                slots.add(slotActual);
            }

            slotActual = slotActual.plusMinutes(15);
        }

        return slots;
    }

}

