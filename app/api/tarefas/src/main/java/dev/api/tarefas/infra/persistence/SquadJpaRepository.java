package dev.api.tarefas.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface SquadJpaRepository extends JpaRepository<SquadEntity, Long> {

    Optional<SquadEntity> findBySlug(String slug);

    @Query("""
            select s from SquadEntity s
            where :incluirArquivados = true or s.arquivado = false
            order by s.ordem, s.nome""")
    List<SquadEntity> listar(boolean incluirArquivados);

    @Query("select coalesce(max(s.ordem), 0) + 1 from SquadEntity s")
    int proximaOrdem();

    @Modifying
    @Transactional
    @Query("delete from SquadEntity s where s.id = :id")
    int apagar(long id);
}
