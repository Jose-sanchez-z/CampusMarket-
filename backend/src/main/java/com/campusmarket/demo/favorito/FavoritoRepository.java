package com.campusmarket.demo.favorito;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface FavoritoRepository extends JpaRepository<Favorito, Long> {
    long countByListaId(Long listaId);
    boolean existsByListaIdAndProductoId(Long listaId, Long productoId);
    Page<Favorito> findByListaIdOrderByFechaAgregadoDescIdDesc(Long listaId, Pageable pagina);

    @Modifying
    @Query("delete from Favorito f where f.listaId = ?1")
    void vaciar(Long listaId);

    @Modifying
    @Query("delete from Favorito f where f.listaId = ?1 and f.productoId = ?2")
    void quitar(Long listaId, Long productoId);

    @Query("""
        select distinct f.productoId from Favorito f join ListaFavoritos l on f.listaId = l.id
        where l.usuarioId = ?1 order by f.productoId
        """)
    List<Long> ids(Long usuarioId, Pageable limite);
}
