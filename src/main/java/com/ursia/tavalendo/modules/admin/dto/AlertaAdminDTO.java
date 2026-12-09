package com.ursia.tavalendo.modules.admin.dto;

/**
 * Algo que pede atenção do ADMIN numa loja.
 *
 * @param tipo       ASSINATURA_VENCIDA, ASSINATURA_VENCENDO ou LOJA_PARADA
 * @param gravidade  ALTA (vencida) ou MEDIA (vencendo, parada)
 * @param mensagem   texto pronto para mostrar
 */
public record AlertaAdminDTO(
        String tipo,
        String gravidade,
        Long estabelecimentoId,
        String estabelecimentoNome,
        String mensagem
) {
}
