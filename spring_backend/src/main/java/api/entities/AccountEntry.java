package api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Movimiento de cuenta por cobrar (tabla {@code account_entries}).
 * El saldo del paciente se deriva de la suma de cargos menos pagos (vista).
 */
@Entity
@Table(name = "account_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountEntry {

    public enum Tipo { charge, payment }

    /**
     * Metodo de pago heredado (columna ENUM historica). Se conserva solo para no
     * perder la informacion de las filas antiguas; el metodo vigente vive en
     * {@link #metodoCodigo}, que apunta al catalogo {@code metodos_pago}.
     *
     * @deprecated usar {@link #metodoCodigo}.
     */
    @Deprecated
    public enum Metodo { EFECTIVO, TARJETA }

    /**
     * Estado del movimiento. Un pago {@code pendiente} no reduce el saldo del
     * paciente y un {@code anulado} tampoco: la vista {@code v_pacientes} solo
     * suma los {@code confirmado}.
     */
    public enum Estado { confirmado, pendiente, anulado }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "paciente_id", nullable = false, length = 8)
    private String pacienteId;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "concepto", nullable = false, length = 120)
    private String concepto;

    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false)
    private Tipo tipo;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo")
    private Metodo metodo;

    /** Codigo del catalogo {@code metodos_pago} (FK). Null en cargos. */
    @Column(name = "metodo_codigo", length = 20)
    private String metodoCodigo;

    /**
     * Copia del nombre del metodo en el momento del cobro. Renombrar o
     * desactivar el catalogo no altera los recibos ya emitidos.
     */
    @Column(name = "metodo_nombre", length = 60)
    private String metodoNombre;

    /** Numero de comprobante / ID de la transaccion bancaria. */
    @Column(name = "referencia", length = 40)
    private String referencia;

    /** Numero del comprobante fiscal autorizado por el SRI (manual). */
    @Column(name = "factura_numero", length = 30)
    private String facturaNumero;

    /** Ruta relativa del adjunto (captura de transferencia, voucher, etc.). */
    @Column(name = "comprobante", length = 255)
    private String comprobante;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    @Builder.Default
    private Estado estado = Estado.confirmado;

    /** Usuario que registro el cobro (atribucion incluso si el turno se comparte). */
    @Column(name = "registrado_por", length = 12)
    private String registradoPor;

    @Column(name = "confirmado_por", length = 12)
    private String confirmadoPor;

    @Column(name = "confirmado_at")
    private LocalDateTime confirmadoAt;

    @Column(name = "anulado_motivo", length = 255)
    private String anuladoMotivo;

    @Column(name = "anulado_por", length = 12)
    private String anuladoPor;

    @Column(name = "anulado_at")
    private LocalDateTime anuladoAt;

    /**
     * Sesion de caja a la que pertenece el cobro (la abierta del usuario que
     * lo registro). Null si no habia caja abierta: no entra en ningun arqueo.
     */
    @Column(name = "caja_sesion_id")
    private Long cajaSesionId;

    @Column(name = "appointment_id", length = 12)
    private String appointmentId;

    @Column(name = "tratamiento_codigo", length = 12)
    private String tratamientoCodigo;

    @Column(name = "odontologo_codigo", length = 12)
    private String odontologoCodigo;

    @Column(name = "consultorio_codigo", length = 12)
    private String consultorioCodigo;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
