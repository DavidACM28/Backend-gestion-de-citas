package pe.incubadora.backend.api;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import pe.incubadora.backend.dtos.ErrorResponseDTO;
import pe.incubadora.backend.dtos.RegistroPacienteDTO;
import pe.incubadora.backend.entities.PacienteEntity;
import pe.incubadora.backend.services.PacienteService;
import pe.incubadora.backend.services.UsuarioService;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.HashMap;
import java.util.Map;


/**
 * REST controller responsible for managing patient-related operations.
 *
 * <p>This controller provides endpoints for patient registration
 * and retrieval of patient records in a paginated format.</p>
 *
 * <p>The registration process includes validation of user credentials,
 * document type and number, and ensures that the role assigned
 * corresponds to a patient account.</p>
 *
 * <p>The controller interacts with {@link UsuarioService} to create
 * the user account and with {@link PacienteService} to manage
 * patient-related data.</p>
 */
@RestController
@RequestMapping("/api/v1")
public class PacienteController {

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private PacienteService pacienteService;

    /**
     * Handles database constraint violations when attempting to create
     * a user with a username that already exists.
     *
     * @return a {@link ResponseEntity} containing a validation error response
     */
    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    public ResponseEntity<Object> handleSQLIntegrityConstraintViolationException() {
        ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "El nombre de usuario ya existe");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponseDTO);
    }

    /**
     * Registers a new patient in the system.
     *
     * <p>This endpoint validates the provided registration data,
     * including role verification and document number format
     * depending on the document type (NIF, NIE, or Passport).</p>
     *
     * <p>If the validation succeeds, the system creates a user
     * account and associates it with a patient profile.</p>
     *
     * @param registro the data transfer object containing user
     *                 and patient registration information
     * @param result validation result containing potential field errors
     * @return a {@link ResponseEntity} indicating the result of the registration process
     */
    @PostMapping("/pacientes")
    public ResponseEntity<Object> register(@Valid @RequestBody RegistroPacienteDTO registro, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errores = new HashMap<>();
            result.getFieldErrors().forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
            Map<String, Object> response = new HashMap<>();
            response.put("code", "VALIDATION_ERROR");
            response.put("errors", errores);
            return ResponseEntity.badRequest().body(response);
        }
        if (!registro.getRol().equalsIgnoreCase("PACIENTE")) {
            ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "Esta ruta es solo para el registro de pacientes");
            return ResponseEntity.badRequest().body(errorResponseDTO);
        }

        if (registro.getPaciente().getDocTipo().equalsIgnoreCase("NIF")){
            if (registro.getPaciente().getDocNumero().trim().length() != 11) {
                ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "El NIF debe tener 11 dígitos");
                return ResponseEntity.badRequest().body(errorResponseDTO);
            }
        }
        else if (registro.getPaciente().getDocTipo().equalsIgnoreCase("NIE")){
            if (registro.getPaciente().getDocNumero().trim().length() != 9) {
                ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "El NIE debe tener 9 dígitos");
                return ResponseEntity.badRequest().body(errorResponseDTO);
            }
        }
        else if (registro.getPaciente().getDocTipo().equalsIgnoreCase("Pasaporte")){
            if (registro.getPaciente().getDocNumero().trim().length() != 9) {
                ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "El Pasaporte debe tener 9 dígitos");
                return ResponseEntity.badRequest().body(errorResponseDTO);
            }
        }

        if (!usuarioService.crearUsuarioPaciente(registro)) {
            ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "El usuario debe tener un paciente");
            return ResponseEntity.badRequest().body(errorResponseDTO);
        }
        return new ResponseEntity<>("Paciente registrado con éxito", HttpStatus.OK);
    }

    /**
     * Retrieves a paginated list of patients.
     *
     * <p>The results are returned in pages with a fixed size of
     * 10 records per page.</p>
     *
     * @param numeroPagina the page number to retrieve
     * @return a {@link ResponseEntity} containing a page of {@link PacienteEntity} objects
     */
    @GetMapping("/pacientes")
    public ResponseEntity<Page<PacienteEntity>> findAll(
        @RequestParam Integer numeroPagina
    ) {
        Pageable pageable = Pageable.ofSize(10).withPage(numeroPagina);
        return ResponseEntity.ok().body(pacienteService.findAll(pageable));
    }
}
