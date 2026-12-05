package dev.api.agente.infra.persistence;

import dev.api.agente.core.domain.ConfigWhatsapp;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Espelho da tabela {@code whatsapp_config} (uma linha por usuario). */
@Entity
@Table(name = "whatsapp_config")
class WhatsappConfigEntity {
    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;
    @Column(name = "grupo_geomis_jid")
    private String grupoGeomisJid;
    @Column(name = "grupo_geomis_nome")
    private String grupoGeomisNome;
    @Column(name = "palavras_chave")
    private String palavrasChave;

    protected WhatsappConfigEntity() { }

    static WhatsappConfigEntity de(long usuarioId, ConfigWhatsapp c) {
        WhatsappConfigEntity e = new WhatsappConfigEntity();
        e.usuarioId = usuarioId;
        e.grupoGeomisJid = c.grupoGeomisJid();
        e.grupoGeomisNome = c.grupoGeomisNome();
        e.palavrasChave = c.palavrasChave() == null ? "" : c.palavrasChave();
        return e;
    }

    ConfigWhatsapp paraDominio() {
        return new ConfigWhatsapp(grupoGeomisJid, grupoGeomisNome, palavrasChave);
    }
}
