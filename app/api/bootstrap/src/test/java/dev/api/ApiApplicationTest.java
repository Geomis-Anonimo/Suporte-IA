package dev.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Sobe a aplicacao inteira num Postgres real: confere que os modulos se ligam, que o Flyway aplicou as
 * migracoes de todos os modulos (o Hibernate valida as entidades contra elas) e as regras de indice.
 */
@SpringBootTest(properties = "lembretes.job.intervalo-ms=3600000")
@Import(PostgresDeTeste.class)
class ApiApplicationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayCriouAsTabelasDeTodosOsModulos() {
        List<String> tabelas = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);
        assertThat(tabelas).contains("lembrete", "disparo", "squad", "projeto", "tarefa", "documento", "documento_versao",
                "anexo", "contato", "flyway_schema_history");
    }

    @Test
    void indicesPlanejadosExistem() {
        List<String> indices = jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE schemaname = 'public'", String.class);
        assertThat(indices).contains("idx_lembrete_disparo", "uk_disparo_ocorrencia", "uk_squad_slug", "uk_projeto_slug",
                "idx_tarefa_coluna", "idx_tarefa_projeto", "idx_tarefa_concluidas", "idx_documento_busca", "uk_documento_caminho",
                "idx_documento_squad", "idx_documento_tipo", "idx_documento_tags", "uk_documento_versao", "uk_anexo_nome",
                "uk_contato_email");
    }

    /** Regra do banco: toda chave estrangeira tem um indice que comeca pelas colunas dela. */
    @Test
    void todaChaveEstrangeiraTemIndice() {
        List<String> semIndice = jdbc.queryForList("""
                SELECT c.conrelid::regclass || '.' || c.conname
                FROM pg_constraint c
                WHERE c.contype = 'f'
                  AND NOT EXISTS (
                    SELECT 1 FROM pg_index i
                    WHERE i.indrelid = c.conrelid
                      AND (string_to_array(i.indkey::text, ' ')::int2[])[1:array_length(c.conkey, 1)] = c.conkey)
                """, String.class);
        assertThat(semIndice).isEmpty();
    }
}
