package com.ursia.tavalendo.modules.notificacao.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Interpreta as mensagens recebidas pelo bot e devolve a resposta a enviar ao chat.
 * Comandos: {@code /start}, {@code /ajuda}, {@code /vincular CODIGO} e {@code /desvincular}.
 */
@Service
@RequiredArgsConstructor
public class TelegramBotService {

    static final String AJUDA = "Olá! Eu aviso sobre produtos perto do vencimento no TaValendo.\n\n"
            + "Para receber os alertas aqui, gere um código no app (Notificações > Vincular Telegram) "
            + "e envie:\n/vincular CODIGO\n\n"
            + "Para parar de receber: /desvincular";

    private final NotificacaoService notificacaoService;

    /** @return resposta a enviar ao chat, ou null se não houver o que responder */
    public String responder(long chatId, String mensagem) {
        if (mensagem == null || mensagem.isBlank()) {
            return null;
        }
        String[] partes = mensagem.trim().split("\\s+", 2);
        // "/vincular@meu_bot" em grupos: remove o sufixo do bot.
        String comando = partes[0].toLowerCase(Locale.ROOT).replaceAll("@.*$", "");
        String argumento = partes.length > 1 ? partes[1].trim() : "";

        return switch (comando) {
            case "/start", "/ajuda", "/help" -> AJUDA;
            case "/vincular" -> vincular(chatId, argumento);
            case "/desvincular" -> notificacaoService.desvincularPorChat(chatId)
                    ? "Pronto, você não receberá mais alertas por aqui."
                    : "Este chat não está vinculado a nenhuma conta.";
            default -> AJUDA;
        };
    }

    private String vincular(long chatId, String codigo) {
        if (codigo.isEmpty()) {
            return "Informe o código gerado no app. Exemplo:\n/vincular ABCD2345";
        }
        return notificacaoService.vincularTelegram(chatId, codigo)
                .map(nome -> "Vinculado! Olá, " + nome + ". Você receberá o resumo diário de validade por aqui.")
                .orElse("Código inválido ou expirado. Gere um novo código no app e tente novamente.");
    }
}
