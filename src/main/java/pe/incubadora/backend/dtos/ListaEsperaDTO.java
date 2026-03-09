package pe.incubadora.backend.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ListaEsperaDTO {

    @NotNull(message = "El doctor es obligatorio")
    private Long doctorId;

    @NotNull(message = "El paciente es obligatorio")
    private Long pacienteId;

    @NotNull(message = "La fecha es obligatoria")
    @NotBlank(message = "La fecha es obligatoria")
    private String fecha;
}
