package com.ursia.tavalendo.exception.custom;

/**
 * Lançada quando o usuário pertence a um estabelecimento com a assinatura suspensa.
 * Resulta em HTTP 402 (Payment Required), que o app usa para encerrar a sessão
 * e orientar o contato com o suporte.
 */
public class AssinaturaSuspensaException extends RuntimeException {

    public static final String MENSAGEM =
            "O acesso desta loja está suspenso. Fale com o suporte do TaValendo para regularizar a assinatura.";

    public AssinaturaSuspensaException() {
        super(MENSAGEM);
    }
}
