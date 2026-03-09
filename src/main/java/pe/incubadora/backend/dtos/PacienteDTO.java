package pe.incubadora.backend.dtos;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pe.incubadora.backend.utils.DocTipo;
import pe.incubadora.backend.utils.Rol;
import pe.incubadora.backend.utils.ValidEnum;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PacienteDTO {

    @NotNull(message = "El tipo de documento del paciente es obligatorio")
    @ValidEnum(enumClass = DocTipo.class, message = "Tipo de documento no válido. Los valores permitidos son: NIF, NIE, PASAPORTE.")
    private String docTipo;
    @NotBlank(message = "El numero de documento del paciente es obligatorio")
    @Size(min = 7, message = "El numero de documento debe ser acorde al tipo de documento")
    private String docNumero;
    @NotBlank(message = "El nombre del paciente es obligatorio")
    @Size(min = 3, message = "El mínimo de caracteres para el nombre es 3")
    private String nombre;
    @NotBlank(message = "El email del paciente es obligatorio")
    @Email(message = "El email proporcionado no es válido")
    private String email;
    @NotBlank(message = "El número de telefono del paciente es obligatorio")
    @Pattern(regexp = "^[+]\\d{11,15}$",
        message = "El número de teléfono debe tener el formato internacional válido, por ejemplo: +51973797799")
    private String telefono;

}
