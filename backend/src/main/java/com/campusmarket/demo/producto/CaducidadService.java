package com.campusmarket.demo.producto;

import com.campusmarket.demo.auth.EmailService;
import com.campusmarket.demo.catalogo.CatalogoException.Conflicto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class CaducidadService {
    // Los hilos de Spring conservan el cargador de las plantillas dentro del JAR.
    private final Executor tareas;
    private static final Logger log = LoggerFactory.getLogger(CaducidadService.class);
    private final ProductoRepository productos;
    private final EmailService correo;
    private final boolean habilitada;
    private final int dias;
    private final int avisoDias;
    private final String panel;
    private final AtomicBoolean ejecutando = new AtomicBoolean();
    private volatile Instant siguiente = Instant.MIN;

    public CaducidadService(ProductoRepository productos, EmailService correo,
            @Qualifier("applicationTaskExecutor") Executor tareas,
            @Value("${campusmarket.caducidad.habilitada}") boolean habilitada,
            @Value("${campusmarket.caducidad.dias}") int dias,
            @Value("${campusmarket.caducidad.aviso-dias}") int avisoDias,
            @Value("${campusmarket.frontend.url}") String origen) {
        if (dias < 1 || avisoDias < 0 || avisoDias > dias)
            throw new IllegalArgumentException("El plazo debe ser positivo y el aviso debe estar dentro del plazo");
        this.tareas = tareas;
        this.productos = productos;
        this.correo = correo;
        this.habilitada = habilitada;
        this.dias = dias;
        this.avisoDias = avisoDias;
        this.panel = origen.split(",", 2)[0].strip().replaceAll("/+$", "") + "/panel-vendedor/";
    }

    public record Resultado(int caducados, int avisos) {}

    public Instant vencimiento(Instant renovacion) {
        return renovacion.plus(Duration.ofDays(dias));
    }

    public int expirarVencidos() {
        return productos.expirar(Instant.now().minus(Duration.ofDays(dias)));
    }

    public int enviarAvisos() {
        Instant limite = Instant.now().minus(Duration.ofDays(dias));
        var lote = productos.avisosPendientes(limite.plus(Duration.ofDays(avisoDias)), limite, PageRequest.of(0, 50));
        int enviados = 0;
        for (var aviso : lote) {
            try {
                Duration falta = Duration.between(Instant.now(), vencimiento(aviso.getRenovacion()));
                if (falta.isNegative() || falta.isZero()) continue;
                long restantes = falta.minusNanos(1).toDays() + 1;
                correo.avisarCaducidad(aviso.getCorreo(), aviso.getNombre(), aviso.getTitulo(), restantes, panel + aviso.getId());
                // Sin bloquear la fila durante el envío ni marcar un plazo renovado en paralelo.
                enviados += productos.marcarAviso(aviso.getId(), aviso.getRenovacion(), Instant.now());
            } catch (RuntimeException e) {
                log.warn("Falló el aviso del producto {} ({})", aviso.getId(), e.getClass().getSimpleName());
            }
        }
        return enviados;
    }

    public Resultado ejecutar() {
        if (!ejecutando.compareAndSet(false, true))
            throw new Conflicto("CADUCIDAD_EN_CURSO", "Ya se está revisando la vigencia de las publicaciones");
        return ejecutarLote();
    }

    private Resultado ejecutarLote() {
        try {
            return new Resultado(expirarVencidos(), enviarAvisos());
        } finally {
            ejecutando.set(false);
        }
    }

    @Scheduled(fixedRate = 1, initialDelay = 1, timeUnit = TimeUnit.HOURS)
    public void programada() {
        if (habilitada && ejecutando.compareAndSet(false, true)) ejecutarLote();
    }

    public void alListar() {
        if (!habilitada || Instant.now().isBefore(siguiente) || !ejecutando.compareAndSet(false, true)) return;
        try {
            if (Instant.now().isBefore(siguiente)) {
                ejecutando.set(false);
                return;
            }
            expirarVencidos();
            siguiente = Instant.now().plus(Duration.ofMinutes(5));
            CompletableFuture.runAsync(this::enviarAvisos, tareas).whenComplete((ignorado, fallo) -> {
                ejecutando.set(false);
                if (fallo != null) log.error("No se pudo procesar el lote de avisos", fallo);
            });
        } catch (RuntimeException e) {
            ejecutando.set(false);
            throw e;
        }
    }
}
