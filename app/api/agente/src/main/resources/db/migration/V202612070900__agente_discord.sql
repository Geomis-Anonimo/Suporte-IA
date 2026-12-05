-- Modulo agente (E4): vinculo de cada usuario com a propria conta do Discord (um bot so para todos).
-- O vinculo so nasce quando a pessoa manda ao bot, por DM, o codigo gerado na PWA: isso prova que a conta do
-- Discord e dela (digitar um ID qualquer deixaria alguem receber os dados de outra pessoa).
-- Regra: migracao aplicada nunca e editada; mudanca e sempre um arquivo novo.

CREATE TABLE discord_vinculo (
  usuario_id       bigint PRIMARY KEY,
  discord_id       text UNIQUE,        -- nulo enquanto so existe um codigo pendente
  codigo_hash      text UNIQUE,        -- SHA-256 do codigo de vinculo (o codigo em si nunca e gravado)
  codigo_expira_em timestamptz,
  vinculado_em     timestamptz
);
