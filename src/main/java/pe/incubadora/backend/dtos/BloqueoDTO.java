package pe.incubadora.backend.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BloqueoDTO {

    @NotNull(message = "El doctor del bloqueo es obligatorio")
    private Long doctorId;

    @NotNull(message = "La fecha del bloqueo es obligatoria")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private String fecha;

    @NotNull(message = "La hora de incio del bloqueo es obligatoria")
    @JsonFormat(pattern = "HH:mm")
    private String horaInicio;

    @NotNull(message = "La hora de fin del bloqueo es obligatoria")
    @JsonFormat(pattern = "HH:mm")
    private String horaFin;

    @NotBlank(message = "El motivo del bloqueo es obligatorio")
    private String motivo;

    Boolean force = false;
}
