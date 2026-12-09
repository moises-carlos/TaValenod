package com.ursia.tavalendo.modules.notificacao.dto;

import com.ursia.tavalendo.modules.notificacao.model.CategoriaNotificacao;
import com.ursia.tavalendo.modules.notificacao.model.TipoNotificacao;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Envio de notificação pelo ADMIN a uma ou mais lojas.
 *
 * @param tipo           MENSAGEM (título e texto livres), RESUMO_VALIDADE ou PRODUTOS
 * @param categoria      nível da notificação; obrigatória em MENSAGEM. RESUMO_VALIDADE e PRODUTOS
 *                       são sempre PRODUTO
 * @param titulo         obrigatório em MENSAGEM; nos outros tipos substitui o título automático
 * @param mensagem       obrigatória em MENSAGEM; nos outros tipos vira um recado antes do conteúdo
 * @param produtoIds     produtos citados (só em PRODUTOS, com uma única loja)
 * @param incluirAtencao em RESUMO_VALIDADE, se produtos em atenção entram (padrão: sim)
 */
public record EnviarNotificacaoRequestDTO(
        @NotNull(message = "Informe o tipo da notificação.")
        TipoNotificacao tipo,

        CategoriaNotificacao categoria,

        @NotEmpty(message = "Escolha ao menos uma loja.")
        @Size(max = 500, message = "Envie para no máximo 500 lojas por vez.")
        List<@NotNull Long> estabelecimentoIds,

        @Size(max = 120, message = "O título pode ter no máximo 120 caracteres.")
        String titulo,

        @Size(max = 2000, message = "A mensagem pode ter no máximo 2000 caracteres.")
        String mensagem,

        @Size(max = 50, message = "Escolha no máximo 50 produtos.")
        List<@NotNull Long> produtoIds,

        Boolean incluirAtencao
) {
}
