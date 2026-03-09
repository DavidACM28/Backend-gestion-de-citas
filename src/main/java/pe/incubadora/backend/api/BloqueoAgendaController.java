package pe.incubadora.backend.api;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import pe.incubadora.backend.dtos.BloqueoDTO;
import pe.incubadora.backend.dtos.ErrorResponseDTO;
import pe.incubadora.backend.entities.BloqueoAgendaEntity;
import pe.incubadora.backend.services.BloqueoAgendaService;
import pe.incubadora.backend.utils.CrearBloqueoResult;
import pe.incubadora.backend.utils.EliminarBloqueoResult;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * REST controller responsible for managing schedule blocks for doctors.
 *
 * <p>This controller provides endpoints to create, retrieve, and delete
 * schedule blocks in a doctor's agenda. A schedule block prevents
 * appointments from being scheduled within a specific time range.</p>
 *
 * <p>The controller validates request data such as date and time formats
 * and ensures that schedule blocks do not conflict with existing
 * appointments or other blocks.</p>
 */
@RestController
@RequestMapping("/api/v1")
public class BloqueoAgendaController {
    @Autowired
    private BloqueoAgendaService bloqueoAgendaService;

    /**
     * Handles database integrity violations when attempting to create
     * a schedule block that conflicts with an existing block.
     *
     * @return a {@link ResponseEntity} containing a conflict error response
     */
    @ExceptionHandler(UnexpectedRollbackException.class)
    public ResponseEntity<Object> handleSQLIntegrityException() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
            new ErrorResponseDTO("BLOQUEO_CONFLICT", "Ya existe un bloqueo en este rango de hora"));
    }

    /**
     * Handles errors when a provided date does not match the expected format.
     *
     * @return a {@link ResponseEntity} indicating that the date format is invalid
     */
    @ExceptionHandler(DateTimeParseException.class)
    public ResponseEntity<Object> handleDateTimeParseException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Fecha invalida. Use formato yyyy-MM-dd"));
    }

    /**
     * Handles errors caused by invalid parameter types in request filters.
     *
     * @return a {@link ResponseEntity} indicating that filter parameters
     *         were sent with an incorrect format
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Object> handleTypeMismatchException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Asegúrese de que los filtros se envíen con el formato correcto"));
    }

    /**
     * Creates a new schedule block for a doctor's agenda.
     *
     * <p>The request is validated to ensure that the provided date,
     * start time, and end time follow the correct format. The system
     * also verifies that the block does not conflict with existing
     * appointments or other blocks.</p>
     *
     * @param bloqueoDTO the data transfer object containing block details
     * @param result validation result containing potential field errors
     * @return a {@link ResponseEntity} indicating the result of the operation
     */
    @PostMapping("/bloqueos")
    public ResponseEntity<Object> crearBloqueo(@Valid @RequestBody BloqueoDTO bloqueoDTO, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errores = new HashMap<>();
            result.getFieldErrors().forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
            Map<String, Object> response = new HashMap<>();
            response.put("code", "VALIDATION_ERROR");
            response.put("errors", errores);
            return ResponseEntity.badRequest().body(response);
        }
        try{
            LocalDate.parse(bloqueoDTO.getFecha());
        }
        catch (DateTimeParseException e){
            return ResponseEntity.badRequest().body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Fecha invalida. Use formato yyyy-MM-dd"));
        }
        try{
            LocalTime.parse(bloqueoDTO.getHoraInicio());
        }
        catch (DateTimeParseException e){
            return ResponseEntity.badRequest().body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Hora de inicio invalida. Use formato HH:mm"));
        }
        try{
            LocalTime.parse(bloqueoDTO.getHoraFin());
        }
        catch (DateTimeParseException e){
            return ResponseEntity.badRequest().body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Hora de fin invalida. Use formato HH:mm"));
        }
        try {
            CrearBloqueoResult resultado = bloqueoAgendaService.crearBloqueo(bloqueoDTO);
            return switch (resultado) {
                case DOCTOR_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    new ErrorResponseDTO("DOCTOR_NOT_FOUND", "Doctor no encontrado"));
                case CITA_CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO("CITA_CONFLICT", "Ya existe una cita en este rango de hora"));
                case CITA_EN_ATENCION -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO("CITA_CONFLICT", "No se puede crear el bloqueo, hay una cita en atención"));
                case CREATED -> ResponseEntity.status(HttpStatus.CREATED).body(
                    "Bloqueo para el día " + bloqueoDTO.getFecha() + " desde las " + bloqueoDTO.getHoraInicio() + " hasta las " + bloqueoDTO.getHoraFin() + " creado con éxito");
            };
        } catch (Exception e){
            System.out.println(e.getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("BLOQUEO_CONFLICT", "Ya existe un bloqueo en este rango de hora"));
        }
    }

    /**
     * Retrieves a paginated list of schedule blocks using optional filters.
     *
     * <p>Blocks can be filtered by doctor ID and date range. The
     * response is returned as a paginated list.</p>
     *
     * @param doctorId optional doctor identifier used to filter blocks
     * @param fechaDesde optional start date filter
     * @param fechaHasta optional end date filter
     * @param page page number used for pagination
     * @return a {@link ResponseEntity} containing the filtered schedule blocks
     */
    @GetMapping("/bloqueos")
    public ResponseEntity<Object> getBloqueosConFiltros(
        @RequestParam(required = false) Long doctorId,
        @RequestParam(required = false) String fechaDesde,
        @RequestParam(required = false) String fechaHasta,
        @RequestParam int page
    ){
        LocalDate desde = fechaDesde != null ? LocalDate.parse(fechaDesde, DateTimeFormatter.ISO_DATE) : null;
        LocalDate hasta = fechaHasta != null ? LocalDate.parse(fechaHasta, DateTimeFormatter.ISO_DATE) : null;
        if (desde != null && hasta != null && !desde.isBefore(hasta) && !desde.isEqual(hasta)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "La fecha límite de busqueda no puede ser antes de la fecha de inicio de busqueda "));
        }
        Page<BloqueoAgendaEntity> bloqueos = bloqueoAgendaService.getBloqueosConFiltros(doctorId, desde, hasta, page);
        return  ResponseEntity.status(HttpStatus.OK).body(bloqueos);
    }

    /**
     * Deletes a schedule block from the system.
     *
     * @param id the identifier of the schedule block to delete
     * @return a {@link ResponseEntity} indicating whether the block
     *         was successfully deleted or not found
     */
    @DeleteMapping("/bloqueos/{id}")
    public ResponseEntity<Object> deleteBloqueo(@PathVariable Long id){
        EliminarBloqueoResult resultado = bloqueoAgendaService.EliminarBloqueo(id);
        return switch (resultado){
            case BLOQUEO_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new  ErrorResponseDTO("BLOQUEO_NOT_FOUND", "Bloqueo no encontrado"));
            case DELETED -> ResponseEntity.status(HttpStatus.NO_CONTENT).body("Bloqueo eliminado");
        };
    }
}
