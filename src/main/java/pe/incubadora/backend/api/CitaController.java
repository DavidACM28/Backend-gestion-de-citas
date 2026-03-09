package pe.incubadora.backend.api;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import pe.incubadora.backend.dtos.ActualizarCitaDTO;
import pe.incubadora.backend.dtos.CitaDTO;
import pe.incubadora.backend.dtos.ErrorResponseDTO;
import pe.incubadora.backend.dtos.ListaEsperaDTO;
import pe.incubadora.backend.entities.CitaEntity;
import pe.incubadora.backend.repositories.DoctorRepository;
import pe.incubadora.backend.repositories.PacienteRepository;
import pe.incubadora.backend.services.CitaService;
import pe.incubadora.backend.services.ListaEsperaService;
import pe.incubadora.backend.utils.ActualiarCitaResult;
import pe.incubadora.backend.utils.CambiarEstadoCitaResult;
import pe.incubadora.backend.utils.CrearCitaResult;
import pe.incubadora.backend.utils.CrearListaEsperaResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REST controller responsible for managing medical appointments.
 *
 * <p>This controller exposes endpoints for creating, retrieving, updating,
 * confirming, starting, finishing, and cancelling appointments. It also
 * provides filtering capabilities and integrates with the waiting list
 * system when appointment conflicts occur.</p>
 *
 * <p>The controller performs request validation and returns standardized
 * error responses when validation or business rules are violated.</p>
 *
 */
@RestController
@RequestMapping("/api/v1")
public class CitaController {
    @Autowired
    private CitaService citaService;
    @Autowired
    private ListaEsperaService listaEsperaService;

    private final List<Integer> tiempoValido = List.of(15, 30, 45, 60);

    /**
     * Handles errors when a request parameter has an invalid data type.
     *
     * @return a {@link ResponseEntity} containing a validation error response
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Object> handleTypeMismatchException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Asegúrese de que los filtros se envíen con el formato correcto"));
    }

    /**
     * Handles illegal argument exceptions usually caused by invalid filter values.
     *
     * @return a {@link ResponseEntity} containing a validation error response
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleIllegalArgumentException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Asegúrese de que los filtros se envíen con el formato correcto"));
    }

    /**
     * Handles errors when required request parameters are missing.
     *
     * @return a {@link ResponseEntity} indicating that required parameters were not provided
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Object> handleMissingServletRequestParameterException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Los parámetros: size, page, y sort, son obligatorios"));
    }

    /**
     * Handles date parsing errors when a date does not match the expected format.
     *
     * @return a {@link ResponseEntity} indicating that the provided date format is invalid
     */
    @ExceptionHandler(DateTimeParseException.class)
    public ResponseEntity<Object> handleDateTimeParseException() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "Fecha invalida. Use formato yyyy-MM-dd"));
    }

    /**
     * Creates a new medical appointment.
     *
     * <p>The request is validated to ensure the correct format for date and time,
     * a valid duration, and that the appointment is scheduled at least two hours
     * in advance. If a scheduling conflict occurs, the patient may optionally be
     * added to the waiting list.</p>
     *
     * @param cita the appointment data transfer object containing appointment details
     * @param result validation result containing potential field errors
     * @return a {@link ResponseEntity} indicating the result of the operation
     */
    @PostMapping("/citas")
    public ResponseEntity<Object> crearCita(@Valid @RequestBody CitaDTO cita, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errores = new HashMap<>();
            result.getFieldErrors().forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
            Map<String, Object> response = new HashMap<>();
            response.put("code", "VALIDATION_ERROR");
            response.put("errors", errores);
            return ResponseEntity.badRequest().body(response);
        }

        try{
            LocalDate.parse(cita.getFecha());
        }
        catch (DateTimeParseException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Fecha invalida. Use formato yyyy-MM-dd"));
        }
        try{
            LocalTime.parse(cita.getHoraInicio());
        }
        catch (DateTimeParseException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Hora invalida. Use formato HH:mm"));
        }
        if (LocalDateTime.of(LocalDate.parse(cita.getFecha()), LocalTime.parse(cita.getHoraInicio())).isBefore(LocalDateTime.now().plusMinutes(120))) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "La cita debe ser creada con por lo menos 2 horas de anticipación"));
        }
        if (!tiempoValido.contains(cita.getDuracionMin())){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Duración inválida. La duración en minutos debe ser: 15 o 30 o 45 o 60"));
        }
        try{
            CrearCitaResult resultado = citaService.crearCita(cita);
            return switch (resultado) {
                case DOCTOR_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    new ErrorResponseDTO("DOCTOR_NOT_FOUND", "Doctor no encontrado"));
                case  PACIENTE_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    new ErrorResponseDTO("PACIENTE_NOT_FOUND", "Paciente no encontrado"));
                case BLOQUEO_CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO("BLOQUEO_CONFLICT", "Hay un bloqueo que no permite agendar la cita"));
                case PACIENTE_INVALIDO -> ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponseDTO("VALIDATION_ERROR", "No se puede crear una cita para otro paciente"));
                case CREATED -> ResponseEntity.status(HttpStatus.CREATED).body(
                    "Cita para el " + cita.getFecha() + " a las " + cita.getHoraInicio() + " creada con éxito");
            };
        }
        catch (Exception e){
            if (!cita.isCrearEspera()){
                return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO("CITA_CONFLICT", "Ya existe una cita en este rango de hora"));
            }
            ListaEsperaDTO listaEspera = new ListaEsperaDTO();
            listaEspera.setDoctorId(cita.getDoctorId());
            listaEspera.setPacienteId(cita.getPacienteId());
            listaEspera.setFecha(cita.getFecha());
            CrearListaEsperaResult resultado = listaEsperaService.crearListaEspera(listaEspera);
            return switch (resultado){
                case PACIENTE_EN_LISTA -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO(
                        "CITA_CONFLICT",
                        "Ya existe una cita en este rango de hora y el paciente ya está el la lista de espera para este doctor"));
                case LISTA_LLENA ->  ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO(
                        "CITA_CONFLICT",
                        "Ya existe una cita en este rango de hora y la lista de espera para este doctor ya esta llena"));
                case CREATED ->  ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponseDTO(
                        "CITA_CONFLICT",
                        "Ya existe una cita en este rango de hora, se registró al paciente en lista de espera"));
                default -> ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Erro desconocido");
            };
        }
    }

    /**
     * Retrieves an appointment by its unique identifier.
     *
     * @param id the identifier of the appointment
     * @return a {@link ResponseEntity} containing the appointment if found,
     *         or an error response if it does not exist
     */
    @GetMapping("/citas/{id}")
    public ResponseEntity<Object> getCita(@PathVariable Long id) {

        Optional<CitaEntity> cita = citaService.getById(id);
        if (cita.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("CITA_NOT_FOUND", "Cita no encontrada"));
        }
        return ResponseEntity.status(HttpStatus.OK).body(cita.get());
    }

    /**
     * Retrieves a paginated list of appointments using optional filters.
     *
     * <p>Supported filters include doctor ID, patient ID, date range,
     * and appointment status. Pagination and sorting parameters are required.</p>
     *
     * @param doctorId optional doctor identifier
     * @param pacienteId optional patient identifier
     * @param fechaDesde optional start date filter
     * @param fechaHasta optional end date filter
     * @param estado optional appointment status
     * @param page page number for pagination
     * @param size number of records per page
     * @param sort sorting criteria
     * @return a {@link ResponseEntity} containing a paginated list of appointments
     */
    @GetMapping("/citas")
    public ResponseEntity<Object> obtenerCitas(
        @RequestParam(required = false) Long doctorId,
        @RequestParam(required = false) Long pacienteId,
        @RequestParam(required = false) String fechaDesde,
        @RequestParam(required = false) String fechaHasta,
        @RequestParam(required = false) String estado,
        @RequestParam int page,
        @RequestParam int size,
        @RequestParam String sort
    ) {
        LocalDate desde = fechaDesde != null ? LocalDate.parse(fechaDesde, DateTimeFormatter.ISO_DATE) : null;
        LocalDate hasta = fechaHasta != null ? LocalDate.parse(fechaHasta, DateTimeFormatter.ISO_DATE) : null;
        if (desde != null && hasta != null && !desde.isBefore(hasta) && !desde.isEqual(hasta)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "La fecha límite de busqueda no puede ser antes de la fecha de inicio de busqueda "));
        }

        Page<CitaEntity> citas = citaService.getCitasConFiltros(doctorId, pacienteId, desde, hasta, estado, page, size, sort);
        return ResponseEntity.status(HttpStatus.OK).body(citas);
    }

    /**
     * Updates an existing appointment.
     *
     * <p>Only appointments with the appropriate status can be modified.
     * The method validates the date format, time format, and allowed
     * duration values before attempting the update.</p>
     *
     * @param id the identifier of the appointment to update
     * @param citaDTO the object containing updated appointment data
     * @return a {@link ResponseEntity} indicating the result of the update operation
     */
    @PutMapping("/citas/{id}")
    public ResponseEntity<Object> updateCita(@PathVariable Long id, @RequestBody ActualizarCitaDTO citaDTO) {
        if (citaDTO == null) return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            new ErrorResponseDTO("VALIDATION_ERROR", "La nueva cita no puede ser nula"));
        if (citaDTO.getFecha() != null){
            try{
                LocalDate.parse(citaDTO.getFecha());
            }catch (DateTimeParseException e){
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponseDTO("VALIDATION_ERROR", "El formato de fecha debe ser yyyy-MM-dd"));
            }
        }
        if (citaDTO.getHoraInicio() != null){
            try{
                LocalTime.parse(citaDTO.getHoraInicio());
            }catch (DateTimeParseException e){
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponseDTO("VALIDATION_ERROR", "El formato de hora debe ser HH:mm"));
            }
        }
        if (citaDTO.getDuracionMin() != null){
            if(!tiempoValido.contains(citaDTO.getDuracionMin())){
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponseDTO("VALIDATION_ERROR", "Duración inválida. La duración en minutos debe ser: 15 o 30 o 45 o 60"));
            }
        }
        ActualiarCitaResult resultado = citaService.updateCita(citaDTO, id);
        return switch (resultado){
            case CITA_NOT_FOUD -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
              new ErrorResponseDTO("CITA_NOT_FOUND", "No se encontró una cita con el id "+ id));
            case ESTADO_CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("ESTADO_CONFLICT", "Solo se puede editar una citas con estado SOLICITADA"));
            case BLOQUEO_CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT).body(
              new ErrorResponseDTO("BLOQUEO_CONFLICT", "Hay un bloqueo que no permite agendar la cita"));
            case CITA_CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT).body(
              new ErrorResponseDTO("CITA_CONFLICT", "Ya existe una cita en este rango de hora"));
            case OK -> ResponseEntity.status(HttpStatus.OK).body("La cita se actualizó con éxito");
        };
    }

    /**
     * Confirms an appointment.
     *
     * <p>An appointment can only be confirmed if it is currently in
     * the SOLICITADA (requested) state.</p>
     *
     * @param id the identifier of the appointment
     * @return a {@link ResponseEntity} indicating the result of the operation
     */
    @PatchMapping("/citas/{id}/confirmar")
    public ResponseEntity<Object> confirmarCita(@PathVariable Long id){
        CambiarEstadoCitaResult resultado = citaService.confirmarCita(id);
        return switch (resultado){
            case ESTADO_INVALIDO -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("ESTADO_INVALIDO", "Solo se puede confirmar una cita con estado de SOLICITADA"));
            case CITA_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("CITA_NOT_FOUND", "No se encontró la cita"));
            case OK -> ResponseEntity.status(HttpStatus.OK).body("La cita se confirmó con éxito");
            default ->  ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error desconocido");
        };
    }

    /**
     * Marks an appointment as started.
     *
     * <p>This operation changes the appointment status to
     * EN_ATENCION if the appointment is currently CONFIRMADA.</p>
     *
     * @param id the identifier of the appointment
     * @return a {@link ResponseEntity} indicating the result of the operation
     */
    @PatchMapping("/citas/{id}/iniciarAtencion")
    public ResponseEntity<Object> iniciarAtencionCita(@PathVariable Long id){
        CambiarEstadoCitaResult resultado = citaService.iniciarAtencionCita(id);
        return switch (resultado){
            case ESTADO_INVALIDO -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("ESTADO_INVALIDO", "Solo se puede iniciar la atencion de una cita con estado de CONFIRMADA"));
            case CITA_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("CITA_NOT_FOUND", "No se encontró la cita"));
            case OK -> ResponseEntity.status(HttpStatus.OK).body("La cita se inició con éxito");
            default ->  ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error desconocido");
        };
    }

    /**
     * Marks an appointment as finished.
     *
     * <p>This operation completes an appointment that is currently
     * in the EN_ATENCION state.</p>
     *
     * @param id the identifier of the appointment
     * @return a {@link ResponseEntity} indicating the result of the operation
     */
    @PatchMapping("/citas/{id}/finalizar")
    public ResponseEntity<Object> finalizarCita(@PathVariable Long id){
        CambiarEstadoCitaResult resultado = citaService.finalizarCita(id);
        return switch (resultado){
            case ESTADO_INVALIDO -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("ESTADO_INVALIDO", "Solo se puede finalizar una cita con estado de EN_ATENCION"));
            case CITA_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("CITA_NOT_FOUND", "No se encontró la cita"));
            case OK -> ResponseEntity.status(HttpStatus.OK).body("La cita se finalizó con éxito");
            default ->  ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error desconocido");
        };
    }

    /**
     * Cancels an appointment.
     *
     * <p>The appointment can only be cancelled if it belongs to the authenticated
     * patient and if the cancellation occurs at least two hours before the
     * scheduled appointment time.</p>
     *
     * @param id the identifier of the appointment
     * @return a {@link ResponseEntity} indicating whether the cancellation was successful
     */
    @PatchMapping("/citas/{id}/cancelar")
    public ResponseEntity<Object> cancelarCita(@PathVariable Long id){
        CambiarEstadoCitaResult resultado = citaService.cancelarCita(id);
        return switch (resultado){
            case ESTADO_INVALIDO -> ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ErrorResponseDTO("ESTADO_INVALIDO", "Solo se puede cancelar una cita con estado de SOLICITADA o CONFIRMADA"));
            case OK -> ResponseEntity.status(HttpStatus.OK).body("La cita se canceló con éxito");
            case CITA_NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                new ErrorResponseDTO("CITA_NOT_FOUND", "No se encontró la cita"));
            case PACIENTE_INVALIDO -> ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponseDTO("VALIDATION_ERROR", "Solo puede cancelar sus propias citas"));
            case UNPROCESSABLE_CONTENT -> ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(
                new ErrorResponseDTO("BUSINESS_RULE_VIOLATION", "No se puede cancelar una cita con menos de 2 horas de anticipación"));
        };
    }
}
