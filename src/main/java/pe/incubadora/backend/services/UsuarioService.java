package pe.incubadora.backend.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.incubadora.backend.dtos.RegistroAdministrativoDTO;
import pe.incubadora.backend.dtos.RegistroPacienteDTO;
import pe.incubadora.backend.entities.PacienteEntity;
import pe.incubadora.backend.entities.UsuarioEntity;
import pe.incubadora.backend.repositories.PacienteRepository;
import pe.incubadora.backend.repositories.UsuarioRepository;
import pe.incubadora.backend.utils.Rol;

@Service
public class UsuarioService {
    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PacienteRepository pacienteRepository;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Transactional
    public boolean crearUsuarioPaciente(RegistroPacienteDTO registro){
        PacienteEntity paciente = new PacienteEntity();
        UsuarioEntity usuario = new UsuarioEntity();
        if (registro.getPaciente() != null){
            paciente.setDocNumero(registro.getPaciente().getDocNumero());
            paciente.setEmail(registro.getPaciente().getEmail());
            paciente.setNombre(registro.getPaciente().getNombre());
            paciente.setTelefono(registro.getPaciente().getTelefono());
            paciente.setDocTipo(registro.getPaciente().getDocTipo());
            PacienteEntity pacienteGuardado = pacienteRepository.save(paciente);

            usuario.setRol(Rol.valueOf(registro.getRol()));
            usuario.setPaciente(pacienteGuardado);
            usuario.setPassword(encoder.encode(registro.getPassword()));
            usuario.setUsername(registro.getUsername());
            usuarioRepository.save(usuario);
            return true;
        }
        return false;
    }
    public void crearUsuarioAdministrativo(RegistroAdministrativoDTO registro){
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setRol(Rol.valueOf(registro.getRol()));
        usuario.setUsername(registro.getUsername());
        usuario.setPassword(encoder.encode(registro.getPassword()));
        usuarioRepository.save(usuario);
    }
}
