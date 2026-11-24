package com.example.automotriz.controller;

import com.example.automotriz.service.ReporteService;
import com.example.automotriz.service.ReporteService.ReporteDatos;
import com.example.automotriz.service.VehiculoService;
import com.example.automotriz.util.ReporteExcel;
import com.example.automotriz.util.toast;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

@Controller
@RequestMapping("/reportes")
public class ReporteController {

    // Módulo al que pertenece cada reporte (es el que se resalta en el sidebar)
    private static final Map<String, String> MODULO = Map.of(
            "ingresos", "dashboard",
            "rentabilidad", "dashboard",
            "productividad", "dashboard",
            "rotacion", "almacen",
            "ordenes-estado", "comprobante",
            "historial-vehiculo", "ordenes");

    private static final Map<String, String> URL_MODULO = Map.of(
            "dashboard", "/dashboard",
            "almacen", "/almacen",
            "comprobante", "/comprobante",
            "ordenes", "/ordenes");

    private final ReporteService reporteService;
    private final VehiculoService vehiculoService;

    public ReporteController(ReporteService reporteService, VehiculoService vehiculoService) {
        this.reporteService = reporteService;
        this.vehiculoService = vehiculoService;
    }

    @GetMapping("/{tipo}")
    public String ver(@PathVariable String tipo,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                      @RequestParam(required = false) String estado,
                      @RequestParam(required = false) Integer vehiculoId,
                      Model model, RedirectAttributes redirect) {

        String modulo = MODULO.get(tipo);
        if (modulo == null) return "redirect:/login";   // el handler lo manda a su pantalla de inicio

        LocalDate[] rango = normalizar(desde, hasta);
        ReporteDatos datos;
        try {
            datos = reporteService.generar(tipo, rango[0], rango[1], estado, vehiculoId);
        } catch (IllegalArgumentException e) {
            toast.error(redirect, e.getMessage());
            return "redirect:" + URL_MODULO.get(modulo);
        }

        model.addAttribute("vista", modulo);
        model.addAttribute("reporte", tipo);
        model.addAttribute("moduloUrl", URL_MODULO.get(modulo));
        model.addAttribute("datos", datos);
        model.addAttribute("desde", rango[0]);
        model.addAttribute("hasta", rango[1]);
        model.addAttribute("estado", estado == null ? "" : estado);
        model.addAttribute("vehiculoId", vehiculoId);
        if (tipo.equals("historial-vehiculo")) {
            model.addAttribute("vehiculos", vehiculoService.listarVehiculos());
        }
        return "view/Index";
    }

    @GetMapping("/{tipo}/excel")
    public ResponseEntity<byte[]> excel(@PathVariable String tipo,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                        @RequestParam(required = false) String estado,
                                        @RequestParam(required = false) Integer vehiculoId) throws IOException {
        LocalDate[] rango = normalizar(desde, hasta);
        ReporteDatos datos;
        try {
            datos = reporteService.generar(tipo, rango[0], rango[1], estado, vehiculoId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + datos.archivo() + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(ReporteExcel.generar(datos));
    }

    // Por defecto: del 1 del mes hasta hoy. Si vienen al revés, se intercambian.
    private static LocalDate[] normalizar(LocalDate desde, LocalDate hasta) {
        LocalDate hoy = LocalDate.now();
        LocalDate d = desde != null ? desde : YearMonth.from(hoy).atDay(1);
        LocalDate h = hasta != null ? hasta : hoy;
        return d.isAfter(h) ? new LocalDate[]{h, d} : new LocalDate[]{d, h};
    }
}