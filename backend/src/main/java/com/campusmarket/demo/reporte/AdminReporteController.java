package com.campusmarket.demo.reporte;

import com.campusmarket.demo.sesion.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/reportes")
@RequiereSesion(rol = "ADMIN")
public class AdminReporteController {
    private final ReporteService servicio;
    private final ReporteRepository reportes;

    public AdminReporteController(ReporteService servicio, ReporteRepository reportes) {
        this.servicio = servicio;
        this.reportes = reportes;
    }

    public record Resolucion(String estado, String nota) {}
    public record Resumen(long pendientes) {}

    @GetMapping
    public ReporteService.Pagina listar(@RequestAttribute(SesionInterceptor.ATTR_USUARIO) Usuario admin,
            @RequestParam(defaultValue = "PENDIENTE") String estado,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "15") int tamano) {
        return servicio.listar(admin.getId(), estado, pagina, tamano);
    }

    @GetMapping("/resumen")
    public Resumen resumen(@RequestAttribute(SesionInterceptor.ATTR_USUARIO) Usuario admin) {
        return new Resumen(reportes.pendientes(admin.getId()));
    }

    @PatchMapping("/{id}")
    public ReporteService.Resultado resolver(@PathVariable Long id, @RequestBody Resolucion solicitud,
            @RequestAttribute(SesionInterceptor.ATTR_USUARIO) Usuario admin) {
        return servicio.resolver(id, admin.getId(), solicitud.estado(), solicitud.nota());
    }
}
