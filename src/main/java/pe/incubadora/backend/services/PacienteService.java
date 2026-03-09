package pe.incubadora.backend.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import pe.incubadora.backend.entities.PacienteEntity;
import pe.incubadora.backend.repositories.PacienteRepository;

@Service
public class PacienteService {

    @Autowired
    private PacienteRepository pacienteRepository;

    public Page<PacienteEntity> findAll(Pageable pageable) {
        return pacienteRepository.findAll(pageable);
    }
}
