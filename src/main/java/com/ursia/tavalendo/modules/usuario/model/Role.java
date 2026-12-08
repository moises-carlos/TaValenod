package com.ursia.tavalendo.modules.usuario.model;

/**
 * Enumeração dos perfis de acesso (RBAC) atribuídos aos usuários do sistema.
 * Utilizada para controle de permissões nas rotas da API via {@code @PreAuthorize}.
 */
public enum Role {
    ADMIN,
    GERENTE,
    OPERADOR,
    /** Gerente de uma rede de lojas: visão consolidada e transferências entre as lojas da rede. */
    GERENTE_REDE
}
