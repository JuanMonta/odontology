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

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Sesion de caja de un punto fisico (tabla {@code caja_sesiones}).
 *
 * <p>El punto es un {@code consultorio} (catalogo existente): cada estacion de
 * cobro abre su propia sesion y, al cerrar, arquea el efectivo. Solo puede
 * existir una sesion {@code abierta} por punto: la clave unica
 * {@code uq_caja_abierta} la garantiza con la columna generada
 * {@code abierta_key} (que a su vez no se mapea aqui, la calcula la base).
 *
 * <p>Las sesiones no se borran: el historial de arqueo es auditoria.
 */
@Entity
@Table(name = "caja_sesiones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CajaSesion {

    public enum Estado { abierta, cerrada }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** Punto fisico de cobro (catalogo {@code consultorios}). */
    @Column(name = "consultorio_codigo", nullable = false, length = 12)
    private String consultorioCodigo;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    @Builder.Default
    private Estado estado = Estado.abierta;

    /** Fondo fijo para dar sencillo; entra en el arqueo como parte del esperado. */
    @Column(name = "monto_inicial", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoInicial;

    @Column(name = "abierta_por", nullable = false, length = 12)
    private String abiertaPor;

    @Column(name = "abierta_at", nullable = false)
    private LocalDateTime abiertaAt;

    @Column(name = "observaciones_apertura", length = 255)
    private String observacionesApertura;

    @Column(name = "cerrada_por", length = 12)
    private String cerradaPor;

    @Column(name = "cerrada_at")
    private LocalDateTime cerradaAt;

    /** Cobros confirmados en efectivo (el unico metodo que entra en la caja). */
    @Column(name = "total_efectivo", precision = 10, scale = 2)
    private BigDecimal totalEfectivo;

    /** Cobros confirmados por otros metodos (tarjeta, transferencia, DeUna). */
    @Column(name = "total_otros", precision = 10, scale = 2)
    private BigDecimal totalOtros;

    /** total_efectivo + total_otros. */
    @Column(name = "total_general", precision = 10, scale = 2)
    private BigDecimal totalGeneral;

    @Column(name = "cobros_confirmados", nullable = false)
    @Builder.Default
    private Integer cobrosConfirmados = 0;

    @Column(name = "cobros_pendientes", nullable = false)
    @Builder.Default
    private Integer cobrosPendientes = 0;

    @Column(name = "cobros_anulados", nullable = false)
    @Builder.Default
    private Integer cobrosAnulados = 0;

    /** Arqueo: fondo inicial + efectivo confirmado. */
    @Column(name = "monto_sistema", precision = 10, scale = 2)
    private BigDecimal montoSistema;

    /** Efectivo fisicamente contado al cerrar. */
    @Column(name = "monto_declarado", precision = 10, scale = 2)
    private BigDecimal montoDeclarado;

    /** declarado - sistema; distinta de cero exige observaciones. */
    @Column(name = "diferencia", precision = 10, scale = 2)
    private BigDecimal diferencia;

    @Column(name = "observaciones", length = 255)
    private String observaciones;
}
