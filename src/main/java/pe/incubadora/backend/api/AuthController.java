package pe.incubadora.backend.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import pe.incubadora.backend.dtos.*;
import pe.incubadora.backend.entities.UsuarioEntity;
import pe.incubadora.backend.repositories.UsuarioRepository;
import pe.incubadora.backend.security.JwtGenerador;
import pe.incubadora.backend.services.UsuarioService;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.HashMap;
import java.util.Map;

/**
 * REST controller responsible for authentication and user registration.
 *
 * <p>This controller exposes endpoints for:</p>
 * <ul>
 *     <li>User login with JWT authentication</li>
 *     <li>Patient registration</li>
 *     <li>Administrative user registration</li>
 * </ul>
 *
 * <p>After successful authentication, the system generates a JWT token
 * that must be included in subsequent requests using the Authorization header.</p>
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    /**
     * Service responsible for user-related business logic.
     */
    @Autowired
    private UsuarioService usuarioService;
    /**
     * Spring Security authentication manager used to authenticate credentials.
     */
    @Autowired
    AuthenticationManager authenticationManager;
    /**
     * Utility component used to generate JWT tokens.
     */
    @Autowired
    JwtGenerador jwtGenerador;
    /**
     * Repository used to retrieve user information from the database.
     */
    @Autowired
    UsuarioRepository usuarioRepository;

    /**
     * Handles database constraint violations such as duplicated usernames.
     *
     * @return a standardized error response indicating that the username already exists
     */
    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    public ResponseEntity<Object> handleSQLIntegrityConstraintViolationException() {
        ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "El nombre de usuario ya existe");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponseDTO);
    }

    /**
     * Registers a new patient user in the system.
     *
     * <p>This endpoint validates:</p>
     * <ul>
     *     <li>Request body validation errors</li>
     *     <li>Role must be PACIENTE</li>
     *     <li>Document type and length validation</li>
     * </ul>
     *
     * @param registro DTO containing patient registration data
     * @param result validation result from the request body
     * @return success message or validation error response
     */
    @PostMapping("/register/paciente")
    @Operation(summary = "Registro de paciente", security = {})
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
        return new ResponseEntity<>("Paciente registrado con éxito",HttpStatus.OK);
    }

    /**
     * Authenticates a user and generates a JWT token.
     *
     * <p>If authentication is successful, the method returns a token
     * that must be used in subsequent requests.</p>
     *
     * <p>The response varies depending on whether the user is a patient
     * or an administrative user.</p>
     *
     * @param loginDTO login credentials (username and password)
     * @return authentication response containing the JWT token
     */
    @PostMapping("/login")
    @Operation(summary = "Login de usuario", security = {})
    public ResponseEntity<Object> login (@RequestBody LoginDTO loginDTO) {
        Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(loginDTO.getUsername(), loginDTO.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String token = jwtGenerador.generarToken(authentication);
        UsuarioEntity usuarioEntity = usuarioRepository.findByUsername(loginDTO.getUsername()).orElse(null);
        if (usuarioEntity == null) {
            System.out.println("ola");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorResponseDTO("VALIDATION_ERROR", "El usuario no existe"));
        }
        if (usuarioEntity.getPaciente() == null) {
            return ResponseEntity.status(HttpStatus.OK).body(new AuthAdministrativoResponse(token, "Bearer "));
        }
        return ResponseEntity.status(HttpStatus.OK).body(new AuthPacienteResponseDTO(token, "Bearer ", usuarioEntity.getPaciente()));
    }

    /**
     * Registers a new administrative user.
     *
     * <p>This endpoint is restricted to administrators and
     * prevents the creation of patient users through this route.</p>
     *
     * @param registro administrative registration DTO
     * @param result validation result
     * @return success message or validation errors
     */
    @PostMapping("/register/administrativo")
    public ResponseEntity<Object> registerAdmin(@Valid @RequestBody RegistroAdministrativoDTO registro, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errores = new HashMap<>();
            result.getFieldErrors().forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
            Map<String, Object> response = new HashMap<>();
            response.put("code", "VALIDATION_ERROR");
            response.put("errors", errores);
            return ResponseEntity.badRequest().body(response);
        }
        if (registro.getRol().equalsIgnoreCase("PACIENTE")) {
            ErrorResponseDTO errorResponseDTO = new ErrorResponseDTO("VALIDATION_ERROR", "Esta ruta es solo para el registro de administrativos");
            return ResponseEntity.badRequest().body(errorResponseDTO);
        }
        usuarioService.crearUsuarioAdministrativo(registro);
        return ResponseEntity.ok().body("Usuario administrativo creado con éxito");
    }
}
