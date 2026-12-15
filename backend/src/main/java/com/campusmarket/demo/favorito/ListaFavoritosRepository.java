package com.campusmarket.demo.favorito;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface ListaFavoritosRepository extends JpaRepository<ListaFavoritos, Long> {
    Optional<ListaFavoritos> findByUsuarioIdAndPredeterminadaTrue(Long usuarioId);
    Optional<ListaFavoritos> findByUsuarioIdAndNombreIgnoreCase(Long usuarioId, String nombre);
    long countByUsuarioId(Long usuarioId);
    boolean existsByIdAndUsuarioId(Long id, Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ListaFavoritos> findByIdAndUsuarioId(Long id, Long usuarioId);

    interface Resumen {
        Long getId();
        String getNombre();
        boolean getPredeterminada();
        long getCantidad();
        long getCoincidencias();
    }

    @Query("""
        select l.id as id, l.nombre as nombre, l.predeterminada as predeterminada,
               count(f.id) as cantidad, sum(case when f.productoId = ?2 then 1 else 0 end) as coincidencias
        from ListaFavoritos l left join Favorito f on f.listaId = l.id
        where l.usuarioId = ?1
        group by l.id, l.nombre, l.predeterminada
        order by l.predeterminada desc, lower(l.nombre), l.id
        """)
    List<Resumen> resumen(Long usuarioId, Long productoId);
}
