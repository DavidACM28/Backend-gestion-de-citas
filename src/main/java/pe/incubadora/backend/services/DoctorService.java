package pe.incubadora.backend.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import pe.incubadora.backend.dtos.DoctorDTO;
import pe.incubadora.backend.entities.DoctorEntity;
import pe.incubadora.backend.repositories.DoctorRepository;

@Service
public class DoctorService {

    @Autowired
    private DoctorRepository doctorRepository;

    public Page<DoctorEntity> findAll(Pageable pageable) {
        return  doctorRepository.findAll(pageable);
    }

    public void save(DoctorDTO doctorDTO) {
        DoctorEntity doctorEntity = new DoctorEntity();
        doctorEntity.setNombre(doctorDTO.getNombre());
        doctorEntity.setEspecialidad(doctorDTO.getEspecialidad());
        doctorEntity.setColegiado(doctorDTO.isColegiado());
        doctorEntity.setActivo(doctorDTO.isActivo());
        doctorRepository.save(doctorEntity);
    }
}
