package pe.incubadora.backend.entities;

import jakarta.persistence.Entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "paciente")
public class PacienteEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String docTipo;
    private String docNumero;
    private String nombre;
    private String email;
    private String telefono;

    public PacienteEntity(Long id){
        this.id = id;
    }
}
