package com.example.automotriz.service;

import com.example.automotriz.entity.*;
import com.example.automotriz.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReporteService {

    public record Indicador(String etiqueta, String valor) {}

    public record ReporteDatos(String titulo, String descripcion, String hoja, String archivo,
                               String[] encabezados, List<Object[]> filas, List<Indicador> indicadores) {}

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final BigDecimal IGV_FACTOR = new BigDecimal("1.18");
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private static final List<String> CATEGORIAS = List.of(
            "MANTENIMIENTO", "MOTOR", "FRENOS Y SUSPENSION", "ELECTRICIDAD", "TRANSMISION", "DIAGNOSTICO Y OTROS");
    private static final Map<String, String> NOMBRE_CATEGORIA = Map.of(
            "MANTENIMIENTO", "Mantenimiento", "MOTOR", "Motor",
            "FRENOS Y SUSPENSION", "Frenos y suspensión", "ELECTRICIDAD", "Electricidad",
            "TRANSMISION", "Transmisión", "DIAGNOSTICO Y OTROS", "Diagnóstico y otros");

    private final ComprobanteRepository comprobanteRepository;
    private final OrdenRepository ordenRepository;
    private final OrdenEmpleadoRepository ordenEmpleadoRepository;
    private final DetalleOrdenRepository detalleRepository;
    private final ArticuloRepository articuloRepository;
    private final VehiculoRepository vehiculoRepository;

    public ReporteService(ComprobanteRepository comprobanteRepository,
                          OrdenRepository ordenRepository,
                          OrdenEmpleadoRepository ordenEmpleadoRepository,
                          DetalleOrdenRepository detalleRepository,
                          ArticuloRepository articuloRepository,
                          VehiculoRepository vehiculoRepository) {
        this.comprobanteRepository = comprobanteRepository;
        this.ordenRepository = ordenRepository;
        this.ordenEmpleadoRepository = ordenEmpleadoRepository;
        this.detalleRepository = detalleRepository;
        this.articuloRepository = articuloRepository;
        this.vehiculoRepository = vehiculoRepository;
    }

    @Transactional(readOnly = true)
    public ReporteDatos generar(String tipo, LocalDate desde, LocalDate hasta,
                                String estado, Integer vehiculoId) {
        LocalDateTime ini = desde.atStartOfDay();
        LocalDateTime fin = hasta.plusDays(1).atStartOfDay();
        String periodo = "Del " + desde.format(FECHA) + " al " + hasta.format(FECHA);

        return switch (tipo) {
            case "ingresos" -> ingresos(ini, fin, periodo);
            case "rentabilidad" -> rentabilidad(ini, fin, periodo);
            case "productividad" -> productividad(ini, fin, periodo);
            case "rotacion" -> rotacion(ini, fin, periodo, estado);
            case "ordenes-estado" -> ordenesEstado(ini, fin, periodo, estado);
            case "historial-vehiculo" -> historial(vehiculoId);
            default -> throw new IllegalArgumentException("El reporte solicitado no existe");
        };
    }

    // ---------- 1. Ingresos por periodo (Administrador) ----------

    private ReporteDatos ingresos(LocalDateTime ini, LocalDateTime fin, String periodo) {
        List<ComprobanteEntity> todos = comprobanteRepository.listarPorRango(ini, fin);
        List<ComprobanteEntity> pagados = todos.stream()
                .filter(c -> ComprobanteService.PAGADO.equals(c.getEstadoPago())).toList();

        BigDecimal pendiente = todos.stream()
                .filter(c -> ComprobanteService.PENDIENTE.equals(c.getEstadoPago()))
                .map(ComprobanteEntity::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<LocalDate, List<ComprobanteEntity>> porDia = pagados.stream().collect(
                Collectors.groupingBy(c -> c.getFechaHoraEmision().toLocalDate(), TreeMap::new, Collectors.toList()));

        List<Object[]> filas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<LocalDate, List<ComprobanteEntity>> e : porDia.entrySet()) {
            BigDecimal totalDia = e.getValue().stream().map(ComprobanteEntity::getTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal base = totalDia.divide(IGV_FACTOR, 2, RoundingMode.HALF_UP);
            filas.add(new Object[]{e.getKey().format(FECHA), (long) e.getValue().size(),
                    base, totalDia.subtract(base), totalDia});
            total = total.add(totalDia);
        }

        BigDecimal ticket = pagados.isEmpty() ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(pagados.size()), 2, RoundingMode.HALF_UP);

        return new ReporteDatos("REPORTE DE INGRESOS POR PERIODO",
                "Comprobantes pagados agrupados por día. " + periodo + ".",
                "Ingresos", "reporte_ingresos.xlsx",
                new String[]{"Fecha", "Comprobantes", "Base imponible (S/)", "IGV (S/)", "Total cobrado (S/)"},
                filas,
                List.of(new Indicador("Total cobrado (con IGV)", moneda(total)),
                        new Indicador("Comprobantes pagados", String.valueOf(pagados.size())),
                        new Indicador("Ticket promedio", moneda(ticket)),
                        new Indicador("Pendiente de cobro", moneda(pendiente))));
    }

    // ---------- 2. Rentabilidad por tipo de servicio (Administrador) ----------

    private ReporteDatos rentabilidad(LocalDateTime ini, LocalDateTime fin, String periodo) {
        Map<String, Object[]> datos = new HashMap<>();
        for (Object[] f : detalleRepository.rentabilidadPorCategoria(ini, fin)) {
            datos.put((String) f[0], f);
        }
        BigDecimal total = datos.values().stream().map(f -> (BigDecimal) f[2])
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long servicios = datos.values().stream().mapToLong(f -> ((Number) f[1]).longValue()).sum();

        List<Object[]> filas = new ArrayList<>();
        for (String c : CATEGORIAS) {
            Object[] f = datos.get(c);
            long cantidad = f == null ? 0L : ((Number) f[1]).longValue();
            BigDecimal monto = f == null ? BigDecimal.ZERO.setScale(2) : (BigDecimal) f[2];
            BigDecimal participacion = total.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                    : monto.multiply(CIEN).divide(total, 2, RoundingMode.HALF_UP);
            BigDecimal ticket = cantidad == 0 ? BigDecimal.ZERO.setScale(2)
                    : monto.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP);
            filas.add(new Object[]{NOMBRE_CATEGORIA.get(c), cantidad, monto, participacion, ticket});
        }
        filas.sort((a, b) -> ((BigDecimal) b[2]).compareTo((BigDecimal) a[2]));

        String lider = total.signum() == 0 ? "—" : (String) filas.get(0)[0];

        return new ReporteDatos("REPORTE DE RENTABILIDAD POR TIPO DE SERVICIO",
                "Ingreso (sin IGV) aportado por cada categoría de servicio en órdenes finalizadas. "
                        + periodo + ". El sistema no registra costos, por eso la rentabilidad se mide por aporte.",
                "Rentabilidad", "reporte_rentabilidad_servicios.xlsx",
                new String[]{"Categoría", "Servicios realizados", "Ingreso (S/)",
                        "Participación (%)", "Ticket promedio (S/)"},
                filas,
                List.of(new Indicador("Ingreso por servicios", moneda(total)),
                        new Indicador("Servicios realizados", String.valueOf(servicios)),
                        new Indicador("Categoría líder", lider)));
    }

    // ---------- 3. Productividad del personal (Administrador) ----------

    private ReporteDatos productividad(LocalDateTime ini, LocalDateTime fin, String periodo) {
        List<Object[]> atenciones = ordenEmpleadoRepository.atencionesPorEmpleado(ini, fin);

        Map<Integer, List<Object[]>> porEmpleado = atenciones.stream().collect(
                Collectors.groupingBy(f -> (Integer) f[0], LinkedHashMap::new, Collectors.toList()));

        List<Object[]> filas = new ArrayList<>();
        long totalOrdenes = 0;
        for (List<Object[]> lista : porEmpleado.values()) {
            Object[] p = lista.get(0);
            long ordenes = lista.size();
            BigDecimal monto = lista.stream().map(f -> (BigDecimal) f[6])
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            long minutos = lista.stream().mapToLong(f ->
                    Duration.between((LocalDateTime) f[4], (LocalDateTime) f[5]).toMinutes()).sum();

            BigDecimal promedioMonto = monto.divide(BigDecimal.valueOf(ordenes), 2, RoundingMode.HALF_UP);
            BigDecimal horasProm = BigDecimal.valueOf(minutos)
                    .divide(BigDecimal.valueOf(60L * ordenes), 2, RoundingMode.HALF_UP);

            filas.add(new Object[]{p[2], p[1], p[3], ordenes, monto, promedioMonto, horasProm});
            totalOrdenes += ordenes;
        }
        filas.sort((x, y) -> {
            int c = Long.compare((Long) y[3], (Long) x[3]);
            return c != 0 ? c : ((BigDecimal) y[4]).compareTo((BigDecimal) x[4]);
        });

        return new ReporteDatos("REPORTE DE PRODUCTIVIDAD DEL PERSONAL",
                "Órdenes finalizadas atendidas por cada empleado. " + periodo
                        + ". El tiempo se mide desde la hora de la cita hasta el cierre de la orden.",
                "Productividad", "reporte_productividad_personal.xlsx",
                new String[]{"Código", "Empleado", "Rol", "Órdenes finalizadas", "Monto generado (S/)",
                        "Monto promedio por orden (S/)", "Tiempo promedio (h)"},
                filas,
                List.of(new Indicador("Empleados con actividad", String.valueOf(filas.size())),
                        new Indicador("Órdenes finalizadas", String.valueOf(totalOrdenes)),
                        new Indicador("Más productivo", filas.isEmpty() ? "—" : (String) filas.get(0)[1])));
    }

    // ---------- 4. Rotación de artículos y stock crítico (Almacén) ----------

    private ReporteDatos rotacion(LocalDateTime ini, LocalDateTime fin, String periodo, String filtro) {
        Map<Integer, BigDecimal> consumo = new HashMap<>();
        for (Object[] f : detalleRepository.consumoPorArticulo(ini, fin)) {
            consumo.put((Integer) f[0], (BigDecimal) f[1]);
        }
        boolean soloCriticos = "CRITICO".equalsIgnoreCase(filtro);

        List<Object[]> filas = new ArrayList<>();
        long activos = 0, criticos = 0, altaRotacion = 0, sinMovimiento = 0;

        for (ArticuloEntity a : articuloRepository.findByActivoTrueOrderByNombreAsc()) {
            BigDecimal usado = consumo.getOrDefault(a.getIdArticulo(), BigDecimal.ZERO);
            boolean critico = a.getStock().compareTo(a.getStockMinimo()) <= 0;
            BigDecimal indice = a.getStock().signum() > 0
                    ? usado.divide(a.getStock(), 2, RoundingMode.HALF_UP) : null;

            String clase;
            if (usado.signum() == 0) clase = "Sin movimiento";
            else if (indice == null || indice.compareTo(BigDecimal.ONE) >= 0) clase = "Alta";
            else if (indice.compareTo(new BigDecimal("0.25")) >= 0) clase = "Media";
            else clase = "Baja";

            String estadoStock = a.getStock().signum() == 0 ? "Agotado" : (critico ? "Crítico" : "Suficiente");

            activos++;
            if (critico) criticos++;
            if ("Alta".equals(clase)) altaRotacion++;
            if ("Sin movimiento".equals(clase)) sinMovimiento++;

            if (soloCriticos && !critico) continue;

            filas.add(new Object[]{a.getCodigo(), a.getNombre(), a.getUnidadMedida(), usado,
                    a.getStock(), a.getStockMinimo(), indice == null ? "—" : indice, clase, estadoStock});
        }

        // Críticos primero y, dentro de cada grupo, los de mayor consumo
        filas.sort(Comparator.comparing((Object[] f) -> "Suficiente".equals(f[8]))
                .thenComparing((Object[] x, Object[] y) -> ((BigDecimal) y[3]).compareTo((BigDecimal) x[3])));

        return new ReporteDatos("REPORTE DE ROTACIÓN DE ARTÍCULOS Y STOCK CRÍTICO",
                "Consumo de artículos en órdenes finalizadas. " + periodo
                        + ". Índice de rotación = consumido ÷ stock actual.",
                "Rotacion", "reporte_rotacion_stock.xlsx",
                new String[]{"Código", "Artículo", "Unidad", "Consumido en el período", "Stock actual",
                        "Stock mínimo", "Índice de rotación", "Rotación", "Estado del stock"},
                filas,
                List.of(new Indicador("Artículos activos", String.valueOf(activos)),
                        new Indicador("Stock crítico", String.valueOf(criticos)),
                        new Indicador("Alta rotación", String.valueOf(altaRotacion)),
                        new Indicador("Sin movimiento", String.valueOf(sinMovimiento))));
    }

    // ---------- 5. Estado de las órdenes (Recepcionista) ----------

    private ReporteDatos ordenesEstado(LocalDateTime ini, LocalDateTime fin, String periodo, String estado) {
        String filtro = estado == null ? "" : estado.trim().toUpperCase();
        Set<Integer> conComprobante = new HashSet<>(comprobanteRepository.listarIdsOrden());
        List<OrdenEntity> ordenes = ordenRepository.listarPorRango(ini, fin);

        long pendientes = ordenes.stream().filter(o -> "PENDIENTE".equals(o.getEstado())).count();
        long finalizadas = ordenes.stream().filter(o -> "FINALIZADA".equals(o.getEstado())).count();
        long canceladas = ordenes.stream().filter(o -> "CANCELADA".equals(o.getEstado())).count();
        long sinComprobante = ordenes.stream()
                .filter(o -> "FINALIZADA".equals(o.getEstado()) && !conComprobante.contains(o.getIdOrden())).count();

        List<Object[]> filas = ordenes.stream()
                .filter(o -> filtro.isEmpty() || filtro.equals(o.getEstado()))
                .map(o -> new Object[]{
                        o.getCodigo(),
                        o.getCita().getCliente().getNombre(),
                        o.getCita().getVehiculo().getPlaca(),
                        o.getEstado(),
                        o.getFechaHoraIngreso().format(FECHA_HORA),
                        o.getFechaHoraSalida() == null ? "-" : o.getFechaHoraSalida().format(FECHA_HORA),
                        o.getMontoTotal(),
                        "FINALIZADA".equals(o.getEstado())
                                ? (conComprobante.contains(o.getIdOrden()) ? "Emitido" : "Sin emitir") : "—"})
                .toList();

        return new ReporteDatos("REPORTE DE ESTADO DE LAS ÓRDENES DE SERVICIO",
                "Órdenes ingresadas en el período, con su estado y si ya tienen comprobante. " + periodo + ".",
                "Ordenes", "reporte_estado_ordenes.xlsx",
                new String[]{"Código", "Cliente", "Placa", "Estado", "Ingreso", "Salida",
                        "Monto (S/)", "Comprobante"},
                filas,
                List.of(new Indicador("Finalizadas", String.valueOf(finalizadas)),
                        new Indicador("Pendientes", String.valueOf(pendientes)),
                        new Indicador("Canceladas", String.valueOf(canceladas)),
                        new Indicador("Finalizadas sin comprobante", String.valueOf(sinComprobante))));
    }

    // ---------- 6. Historial de servicios por vehículo (Mecánico) ----------

    private ReporteDatos historial(Integer vehiculoId) {
        String[] encabezados = {"Orden", "Fecha de ingreso", "Diagnóstico", "Servicios",
                "Artículos usados", "Monto (S/)", "Estado"};

        if (vehiculoId == null) {
            return new ReporteDatos("REPORTE DEL HISTORIAL DE SERVICIOS POR VEHÍCULO",
                    "Selecciona un vehículo para ver todas las órdenes que se le han realizado.",
                    "Historial", "historial_vehiculo.xlsx", encabezados, List.of(), List.of());
        }

        VehiculoEntity v = vehiculoRepository.findById(vehiculoId)
                .orElseThrow(() -> new IllegalArgumentException("El vehículo seleccionado no existe"));

        List<OrdenEntity> ordenes = ordenRepository.historialPorVehiculo(vehiculoId);
        List<Object[]> filas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (OrdenEntity o : ordenes) {
            List<String> servicios = new ArrayList<>();
            List<String> articulos = new ArrayList<>();
            for (DetalleOrdenEntity d : detalleRepository.listarPorOrden(o.getIdOrden())) {
                if ("SERVICIO".equals(d.getTipo())) {
                    servicios.add(d.getNombre());
                } else {
                    articulos.add(d.getNombre() + " x" + d.getCantidad().stripTrailingZeros().toPlainString());
                }
            }
            filas.add(new Object[]{o.getCodigo(), o.getFechaHoraIngreso().format(FECHA_HORA), o.getDiagnostico(),
                    servicios.isEmpty() ? "—" : String.join(", ", servicios),
                    articulos.isEmpty() ? "—" : String.join(", ", articulos),
                    o.getMontoTotal(), o.getEstado()});
            total = total.add(o.getMontoTotal());
        }

        String ultima = ordenes.isEmpty() ? "—" : ordenes.get(0).getFechaHoraIngreso().format(FECHA);
        String nombre = v.getMarca() + " " + v.getModelo() + " (" + v.getPlaca() + ")";

        return new ReporteDatos("REPORTE DEL HISTORIAL DE SERVICIOS POR VEHÍCULO",
                "Órdenes realizadas a " + nombre + ", de la más reciente a la más antigua.",
                "Historial", "historial_" + v.getPlaca() + ".xlsx", encabezados, filas,
                List.of(new Indicador("Vehículo", nombre),
                        new Indicador("Propietario", v.getCliente().getNombre()),
                        new Indicador("Órdenes registradas", String.valueOf(ordenes.size())),
                        new Indicador("Monto acumulado", moneda(total)),
                        new Indicador("Última visita", ultima)));
    }

    private static String moneda(BigDecimal monto) {
        return String.format(Locale.US, "S/ %,.2f", monto);
    }
}