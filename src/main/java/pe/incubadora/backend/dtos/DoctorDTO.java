package pe.incubadora.backend.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DoctorDTO {

    @NotBlank(message = "El nombre del doctor es obligatorio")
    private String nombre;
    @NotBlank(message = "La especialidad es obligatoria")
    private String especialidad;
    @NotNull(message = "El estado de colegiatura es obligatorio")
    private boolean colegiado;
    @NotNull(message = "El estado del doctor es obligatorio")
    private boolean activo;
}
