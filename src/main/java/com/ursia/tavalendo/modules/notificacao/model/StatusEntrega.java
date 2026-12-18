package com.ursia.tavalendo.modules.notificacao.model;

/** Resultado da entrega de uma notificação por um canal (push ou Telegram) a um destinatário. */
public enum StatusEntrega {
    /** Ainda não processada. */
    PENDENTE,
    /** Aceita pelo serviço do canal. */
    ENVIADO,
    /** O canal estava disponível, mas o envio falhou. */
    FALHOU,
    /** Canal desligado nas preferências, sem aparelho registrado ou sem Telegram vinculado. */
    INDISPONIVEL
}
