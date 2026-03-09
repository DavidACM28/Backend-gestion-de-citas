package pe.incubadora.backend.api;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cglib.core.Local;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import pe.incubadora.backend.dtos.BloqueoDTO;
import pe.incubadora.backend.dtos.ErrorResponseDTO;
import pe.incubadora.backend.dtos.ListaEsperaDTO;
import pe.incubadora.backend.entities.ListaEsperaEntity;
import pe.incubadora.backend.services.BloqueoAgendaService;
import pe.incubadora.backend.services.ListaEsperaService;
import pe.incubadora.backend.utils.CancelarListaEsperaResult;
import pe.incubadora.backend.utils.CrearBloqueoResult;
import pe.incubadora.backend.utils.CrearListaEsperaResult;
import pe.incubadora.backend.utils.EliminarBloqueoResult;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * REST controller responsible for managing the waiting list for medical appointments.
 *
 * <p>This controller provides endpoints to add patients to a doctor's waiting list,
 * retrieve waiting list records using filters, and cancel waiting list entries.</p>
 *
 * <p>The waiting list is used when an appointment cannot be scheduled due to
 * scheduling conflicts. Patients may join the list and potentially obtain
 * an available slot if one becomes free.</p>
 *
 * <p>The controller validates request parameters and returns standardized
 * error responses when validation rules or business constraints are violated.</p>
 *
 * Base path: /api/v1
 *
 * @since 1.0
 */
@RestController
@RequestMapping("/api/v1")
public class ListaEsperaController {
    @Autowired
    private ListaEsperaService listaEsperaService;

    /**
     * Handles errors caused by invalid parameter types in request filters.
     *
     * @return a {@link ResponseEntity} containing a validation error response
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Object> handleTypeMismatchException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Asegúrese de que los filtros se envíen con el formato correcto"));
    }

    /**
     * Handles errors triggered by invalid argument values in request parameters.
     *
     * @return a {@link ResponseEntity} indicating a validation error
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleIllegalArgumentException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Asegúrese de que los filtros se envíen con el formato correcto"));
    }

    /**
     * Handles cases where required request parameters are missing.
     *
     * @return a {@link ResponseEntity} indicating that the required parameter was not provided
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Object> handleMissingServletRequestParameterException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "El parametro page es obligatorio"));
    }

    /**
     * Adds a patient to the waiting list for a doctor's schedule.
     *
     * <p>The request is validated to ensure that the provided date
     * follows the correct format and is not earlier than the current date.
     * The system also verifies that the doctor and patient exist and that
     * the waiting list has not reached its capacity.</p>
     *
     * @param listaEsperaDTO the data transfer object containing waiting list information
     * @param result validation result containing potential field errors
     * @return a {@link ResponseEntity} indicating the result of the operation
     */
    @PostMapping("/espera")
    ResponseEntity<Object> crearListaEspera(@Valid @RequestBody ListaEsperaDTO listaEsperaDTO, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errores = new HashMap<>();
            result.getFieldErrors().forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
            Map<String, Object> response = new HashMap<>();
            response.put("code", "VALIDATION_ERROR");
            response.put("errors", errores);
            return ResponseEntity.badRequest().body(response);
        }
        LocalDate fecha;
        try{
            fecha = LocalDate.parse(listaEsperaDTO.getFecha());
        }
        catch (DateTimeParseException e){
            return ResponseEntity.badRequest().body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Fecha invalida. Use formato yyyy-MM-dd"));
        }
        if (fecha.isBefore(LocalDate.now())) {
            return ResponseEntity.badRequest().body(
                new ErrorResponseDTO("VALIDATION_ERROR", "La fecha no puede ser antes del dia de hoy"));
        }
        CrearListaEsperaResult resultado = listaEsperaService.crearListaEspera(listaEsperaDTO);
        return switch (resultado){
            case DOCTOR_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("DOCTOR_NOT_FOUND", "Doctor no encontrado"));
            case PACIENTE_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("PACIENTE_NOT_FOUND", "Paciente no encontrado"));
            case PACIENTE_EN_LISTA ->  ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("LISTA_ESPERA_CONFLICT", "El paciente ya está en la lista de espera cone este doctor"));
            case LISTA_LLENA -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("FULL_LIST_CONFLICT", "La lista de espera del día para el doctor esta llena"));
            case CREATED ->  ResponseEntity.status(HttpStatus.CREATED).body("Se añadió a la lista de espera");
        };
    }

    /**
     * Retrieves a paginated list of waiting list entries using optional filters.
     *
     * <p>Entries can be filtered by doctor ID, date, and status.</p>
     *
     * @param doctorId optional doctor identifier used to filter results
     * @param fecha optional date filter
     * @param estado optional status filter
     * @param page page number used for pagination
     * @return a {@link ResponseEntity} containing a paginated list of waiting list entries
     */
    @GetMapping("/espera")
    ResponseEntity<Object> getListaEspera(
        @RequestParam(required = false) Long doctorId,
        @RequestParam(required = false) String fecha,
        @RequestParam(required = false) String estado,
        @RequestParam int page
    ){
        LocalDate fechaParse = null;
        if (fecha != null){
            try {
                fechaParse = LocalDate.parse(fecha);
            }
            catch (DateTimeParseException e){
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponseDTO("VALIDATION_ERROR", "Fecha invalida. Use formato yyyy-MM-dd"));
            }
        }
        Page<ListaEsperaEntity> listaEsperaEntityPage = listaEsperaService.getListaEsperaConFiltros(doctorId, fechaParse, estado, page);
        return  ResponseEntity.status(HttpStatus.OK).body(listaEsperaEntityPage);
    }

    /**
     * Cancels a waiting list entry.
     *
     * <p>The entry can only be cancelled if it is currently in the
     * ACTIVA state. If the entry does not exist or its state does
     * not allow cancellation, an appropriate error response is returned.</p>
     *
     * @param id the identifier of the waiting list entry
     * @return a {@link ResponseEntity} indicating the result of the cancellation operation
     */
    @PatchMapping("espera/{id}/cancelar")
    ResponseEntity<Object> cancelarListaEspera(@PathVariable Long id) {
        CancelarListaEsperaResult resultado = listaEsperaService.cancelarListaEspera(id);
        return switch (resultado){
            case LISTA_ESPERA_NOT_FOUND ->  ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("LISTA_ESPERA_NOT_FOUND", "No se encontró la lista de espera"));
            case ESTADO_INVALIDO ->   ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(
                new ErrorResponseDTO("BUSINESS_RULE_VIOLATION", "Solo se puede cancelar una cita en estado ACTIVA"));
            case CANCELADA ->   ResponseEntity.status(HttpStatus.OK).body("Se canceló la lista de espera");
        };
    }
}
