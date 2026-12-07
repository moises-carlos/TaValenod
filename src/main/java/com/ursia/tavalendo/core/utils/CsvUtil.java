package com.ursia.tavalendo.core.utils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Montagem de CSV para abrir direto no Excel em pt-BR: separador ponto e vírgula, decimal com vírgula,
 * UTF-8 com BOM e quebra de linha CRLF. Textos que começam com {@code = + - @} (ou tab/CR) recebem
 * um apóstrofo à frente para impedir "CSV injection" quando o nome vem de dados cadastrados por usuários.
 */
public final class CsvUtil {

    private static final String BOM = "﻿";

    private CsvUtil() {
    }

    public static String texto(String valor) {
        if (valor == null) {
            return "";
        }
        String seguro = valor;
        if (!seguro.isEmpty() && "=+-@\t\r".indexOf(seguro.charAt(0)) >= 0) {
            seguro = "'" + seguro;
        }
        if (seguro.contains(";") || seguro.contains("\"") || seguro.contains("\n") || seguro.contains("\r")) {
            seguro = "\"" + seguro.replace("\"", "\"\"") + "\"";
        }
        return seguro;
    }

    /** Número com 2 casas e vírgula decimal (ex.: 1234,50). Nunca recebe entrada do usuário. */
    public static String decimal(BigDecimal valor) {
        return valor == null ? "" : valor.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Monta o arquivo; cabeçalho e linhas já devem vir com as células tratadas por {@link #texto}/{@link #decimal}. */
    public static byte[] montar(List<String> cabecalho, List<List<String>> linhas) {
        StringBuilder sb = new StringBuilder(BOM).append(String.join(";", cabecalho)).append("\r\n");
        for (List<String> linha : linhas) {
            sb.append(String.join(";", linha)).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }
}
