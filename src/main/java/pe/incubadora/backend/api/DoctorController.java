package pe.incubadora.backend.api;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.incubadora.backend.dtos.DoctorDTO;
import pe.incubadora.backend.entities.DoctorEntity;
import pe.incubadora.backend.services.DoctorService;

/**
 * REST controller responsible for managing doctors in the system.
 *
 * <p>This controller provides endpoints to register new doctors
 * and retrieve a paginated list of existing doctors.</p>
 *
 * <p>The operations interact with {@link DoctorService} to handle
 * the business logic related to doctor management.</p>
 */
@RestController
@RequestMapping("/api/v1")
public class DoctorController {

    @Autowired
    private DoctorService doctorService;

    /**
     * Creates a new doctor in the system.
     *
     * <p>The request body must contain valid doctor information
     * defined in {@link DoctorDTO}. Validation annotations are
     * applied to ensure the correctness of the provided data.</p>
     *
     * @param doctorDTO the data transfer object containing the doctor information
     * @return a {@link ResponseEntity} indicating that the doctor was successfully created
     */
    @PostMapping("/doctores")
    public ResponseEntity<Object> save(@Valid @RequestBody DoctorDTO doctorDTO) {
        doctorService.save(doctorDTO);
        return  ResponseEntity.ok().body("Doctor guardado con éxito");
    }

    /**
     * Retrieves a paginated list of doctors.
     *
     * <p>The result is returned in pages with a fixed size of 10
     * records per page.</p>
     *
     * @param numeroPagina the page number to retrieve
     * @return a {@link ResponseEntity} containing a page of {@link DoctorEntity} objects
     */
    @GetMapping("/doctores")
    public ResponseEntity<Page<DoctorEntity>> findAll(
        @RequestParam Integer numeroPagina
    ) {
        Pageable pageable = Pageable.ofSize(10).withPage(numeroPagina);
        return ResponseEntity.ok().body(doctorService.findAll(pageable));
    }

}
