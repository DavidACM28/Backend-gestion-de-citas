package pe.incubadora.backend.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.incubadora.backend.entities.PacienteEntity;
import pe.incubadora.backend.entities.UsuarioEntity;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthAdministrativoResponse {
    private String token;
    private String tokenType = "Bearer ";
}
