package pe.incubadora.backend.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.dtos.BloqueoDTO;
import pe.incubadora.backend.dtos.ListaEsperaDTO;
import pe.incubadora.backend.entities.*;
import pe.incubadora.backend.repositories.DoctorRepository;
import pe.incubadora.backend.repositories.ListaEsperaRepository;
import pe.incubadora.backend.repositories.PacienteRepository;
import pe.incubadora.backend.repositories.UsuarioRepository;
import pe.incubadora.backend.utils.CancelarListaEsperaResult;
import pe.incubadora.backend.utils.CrearListaEsperaResult;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class ListaEsperaService {
    @Autowired
    private ListaEsperaRepository listaEsperaRepository;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private PacienteRepository pacienteRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    public CrearListaEsperaResult crearListaEspera(ListaEsperaDTO listaEsperaDTO) {
        LocalDate fecha = LocalDate.parse(listaEsperaDTO.getFecha());
        Long pacienteId = listaEsperaDTO.getPacienteId();
        Long doctorId = listaEsperaDTO.getDoctorId();
        if (!doctorRepository.existsById(doctorId)) {
            return CrearListaEsperaResult.DOCTOR_NOT_FOUND;
        }
        if (!pacienteRepository.existsById(pacienteId)) {
            return CrearListaEsperaResult.PACIENTE_NOT_FOUND;
        }
        if (listaEsperaRepository.existsByPacienteIdAndDoctorIdAndFechaAndEstado(pacienteId, doctorId, fecha, "ACTIVA")) {
            return CrearListaEsperaResult.PACIENTE_EN_LISTA;
        }
        List<ListaEsperaEntity> lista = listaEsperaRepository.findByFechaAndDoctorId(fecha, listaEsperaDTO.getDoctorId());
        if(lista.size() >= 5){
            return CrearListaEsperaResult.LISTA_LLENA;
        }
        ListaEsperaEntity listaEsperaEntity = new ListaEsperaEntity();
        listaEsperaEntity.setDoctor(new DoctorEntity(listaEsperaDTO.getDoctorId()));
        listaEsperaEntity.setFecha(fecha);
        listaEsperaEntity.setPaciente(new PacienteEntity(listaEsperaDTO.getPacienteId()));
        listaEsperaEntity.setPrioridad(lista.size()+1);
        listaEsperaEntity.setEstado("ACTIVA");
        listaEsperaRepository.save(listaEsperaEntity);
        return CrearListaEsperaResult.CREATED;
    }

    public Page<ListaEsperaEntity> getListaEsperaConFiltros(Long doctorId, LocalDate fecha, String estado, int page) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
        assert usuario != null;

        Specification<ListaEsperaEntity> spec = Specification.where((_, _, cb) -> cb.conjunction());

        if (roles.contains("ROLE_PACIENTE")) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("paciente").get("id"), usuario.getPaciente().getId()));
        }
        if (doctorId != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("doctor").get("id"), doctorId));
        }
        if (fecha != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("fecha"), fecha));
        }
        if (estado != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("estado"), estado.toUpperCase()));
        }

        Pageable pageable = PageRequest.of(page, 10);
        return listaEsperaRepository.findAll(spec, pageable);
    }

    @Transactional
    public CancelarListaEsperaResult cancelarListaEspera(Long id){

        ListaEsperaEntity espera = listaEsperaRepository.findById(id).orElse(null);
        if(espera == null){
            return CancelarListaEsperaResult.LISTA_ESPERA_NOT_FOUND;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        List<String> roles = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        UsuarioEntity usuario = usuarioRepository.findByUsername(auth.getName()).orElse(null);
        assert usuario != null;
        if (roles.contains("ROLE_PACIENTE") && !espera.getPaciente().getId().equals(usuario.getPaciente().getId())) {
            return CancelarListaEsperaResult.LISTA_ESPERA_NOT_FOUND;
        }
        if (!espera.getEstado().equals("ACTIVA")) {
            return CancelarListaEsperaResult.ESTADO_INVALIDO;
        }
        Integer prioridadCancelada = espera.getPrioridad();
        espera.setEstado("CANCELADA");
        listaEsperaRepository.save(espera);
        List<ListaEsperaEntity> listaEsperaEntities =
            listaEsperaRepository.findByFechaAndDoctorIdAndEstadoAndPrioridadGreaterThan(espera.getFecha(),espera.getDoctor().getId(),"ACTIVA",prioridadCancelada);

        for(ListaEsperaEntity listaEsperaEntity : listaEsperaEntities){
            listaEsperaEntity.setPrioridad(listaEsperaEntity.getPrioridad() - 1);
        }

        listaEsperaRepository.saveAll(listaEsperaEntities);
        return CancelarListaEsperaResult.CANCELADA;
    }
}
