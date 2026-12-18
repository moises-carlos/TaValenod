package com.ursia.tavalendo.modules.notificacao.model;

import com.ursia.tavalendo.modules.usuario.model.Role;

import java.util.Set;

/**
 * Nível de uma notificação da caixa de entrada. A categoria decide quem da loja recebe:
 * assuntos de cobrança só chegam ao gerente; avisos de produto e comunicados, à loja toda.
 */
public enum CategoriaNotificacao {
    /** Fatura, vencimento e suspensão da assinatura: só o GERENTE. */
    ASSINATURA(Set.of(Role.GERENTE)),
    /** Validade e situação dos produtos: todos da loja. */
    PRODUTO(Set.of(Role.GERENTE, Role.OPERADOR)),
    /** Manutenção, novidades e outros avisos gerais: todos da loja. */
    COMUNICADO(Set.of(Role.GERENTE, Role.OPERADOR));

    private final Set<Role> perfisDestinatarios;

    CategoriaNotificacao(Set<Role> perfisDestinatarios) {
        this.perfisDestinatarios = perfisDestinatarios;
    }

    public boolean alcanca(Role role) {
        return perfisDestinatarios.contains(role);
    }
}
