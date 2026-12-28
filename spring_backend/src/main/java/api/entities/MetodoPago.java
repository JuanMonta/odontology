package api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Metodo de pago del catalogo (tabla {@code metodos_pago}).
 *
 * <p>No es un ENUM a proposito: cada clinica cobra con los medios que tenga
 * abiertos (transferencia de uno o varios bancos, DeUna, cheque, tarjeta) y
 * anadir uno nuevo no debe requerir un ALTER TABLE.
 *
 * <p>Los movimientos historicos guardan ademas una copia del nombre
 * ({@code account_entries.metodo_nombre}) para que renombrar el catalogo no
 * altere los recibos ya emitidos.
 */
@Entity
@Table(name = "metodos_pago")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MetodoPago {

    @Id
    @Column(name = "codigo", length = 20)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 60)
    private String nombre;

    /** Si es true, el cobro exige numero de comprobante / ID de transaccion. */
    @Column(name = "requiere_referencia", nullable = false)
    private Boolean requiereReferencia;

    /**
     * Si es true, el cobro nace en estado pendiente y no reduce el saldo del
     * paciente hasta que recepcion lo confirme contra el banco.
     */
    @Column(name = "requiere_confirmacion", nullable = false)
    private Boolean requiereConfirmacion;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
