package com.campusmarket.demo.config;

import com.campusmarket.demo.sesion.SesionInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final SesionInterceptor sesionInterceptor;
    private final String[] origenes;
    private final String directorioImagenes;

    public WebConfig(SesionInterceptor sesionInterceptor,
                     @Value("${app.cors.origen:http://localhost:5173}") String origenFrontend,
                     @Value("${app.imagenes.directorio:uploads/imagenes}") String directorioImagenes) {
        this.sesionInterceptor = sesionInterceptor;
        this.origenes = Arrays.stream(origenFrontend.split(","))
                .map(String::trim).filter(origen -> !origen.isEmpty()).toArray(String[]::new);
        if (origenes.length == 0 || origenFrontend.contains("*")) {
            throw new IllegalArgumentException("Configura orígenes CORS exactos, sin comodines");
        }
        this.directorioImagenes = directorioImagenes;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sesionInterceptor).addPathPatterns("/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(origenes)
                .allowedHeaders("Accept", "Authorization", "Content-Type")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowCredentials(true);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path rutaAbsoluta = Paths.get(directorioImagenes).toAbsolutePath().normalize();
        String ubicacion = rutaAbsoluta.toUri().toString();
        registry.addResourceHandler("/imagenes/**")
                .addResourceLocations(ubicacion.endsWith("/") ? ubicacion : ubicacion + "/");
    }

    /** Compártelo con E07 (registro): un solo bean de PasswordEncoder en todo el proyecto. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
