package com.ursia.tavalendo.modules.admin.model;

/** Ações do ADMIN registradas no log de auditoria ({@link AcaoAdmin}). */
public enum TipoAcaoAdmin {
    ESTABELECIMENTO_CRIADO,
    ESTABELECIMENTO_EXCLUIDO,
    ASSINATURA_ATUALIZADA,
    GERENTE_CRIADO,
    GERENTE_REDE_CRIADO,
    USUARIO_EXCLUIDO,
    REDE_CRIADA,
    LOJA_VINCULADA_REDE,
    LOJA_DESVINCULADA_REDE,
    NOTIFICACAO_ENVIADA
}
