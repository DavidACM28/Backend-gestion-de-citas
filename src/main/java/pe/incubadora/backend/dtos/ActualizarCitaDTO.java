package pe.incubadora.backend.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ActualizarCitaDTO {
    private Integer duracionMin;
    private String fecha;
    private String horaInicio;
    private String nota;
}
