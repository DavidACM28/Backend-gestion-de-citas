package pe.incubadora.backend.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.incubadora.backend.utils.Rol;
import pe.incubadora.backend.utils.ValidEnum;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RegistroPacienteDTO {
    @NotBlank(message = "El nombre de usuario es obligatorio para el registro")
    private String username;
    @NotBlank(message = "La contraseña es obligatoria para el registro")
    @Size(min = 3, message = "La contraseña debe tener 3 caracteres como mínimo")
    private String password;
    @NotNull(message = "El rol es obligatorio para el registro")
    @ValidEnum(enumClass = Rol.class, message = "Rol no válido. Los valores permitidos son: ADMIN, PACIENTE, RECEPCION.")
    private String rol;
    @Valid
    private PacienteDTO paciente;

}
