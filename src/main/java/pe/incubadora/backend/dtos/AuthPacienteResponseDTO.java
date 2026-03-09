package pe.incubadora.backend.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.incubadora.backend.entities.PacienteEntity;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthPacienteResponseDTO {
    private String token;
    private String tokenType = "Bearer ";
    private PacienteEntity paciente;
}
