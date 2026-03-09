package pe.incubadora.backend.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CitaDTO {

    @NotNull(message = "doctorId es obligatorio")
    private Long doctorId;

    @NotNull(message = "pacienteId es obligatorio")
    private Long pacienteId;

    @NotNull(message = "fecha es obligatoria")
    private String fecha;

    @NotNull(message = "horaInicio es obligatoria")
    private String horaInicio;

    @NotNull(message = "duracionMin es obligatoria")
    @Min(value = 15, message = "duracionMin debe ser uno de 15, 30, 45, 60")
    @Max(value = 60, message = "duracionMin debe ser uno de 15, 30, 45, 60")
    private Integer duracionMin;

    @NotBlank(message = "motivo es obligatorio")
    @Size(min = 5, message = "motivo debe tener al menos 5 caracteres")
    private String motivo;

    private String estado;
    private String nota;

    private boolean crearEspera = false;

    public CitaDTO(Long doctorId, Long pacienteId, String fecha, String horaInicio, Integer duracionMin, String motivo, String estado, String nota) {
        this.doctorId = doctorId;
        this.pacienteId = pacienteId;
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.duracionMin = duracionMin;
        this.motivo = motivo;
        this.estado = estado;
        this.nota = nota;
    }
}
