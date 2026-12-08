package com.ursia.tavalendo;

import com.ursia.tavalendo.core.utils.CsvUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvUtilTest {

    @Test
    void deveNeutralizarFormulasEEscaparSeparadoresEAspas() {
        assertThat(CsvUtil.texto("=SOMA(A1)")).isEqualTo("'=SOMA(A1)");
        assertThat(CsvUtil.texto("+55 81")).isEqualTo("'+55 81");
        assertThat(CsvUtil.texto("-cmd")).isEqualTo("'-cmd");
        assertThat(CsvUtil.texto("@x")).isEqualTo("'@x");
        assertThat(CsvUtil.texto("Loja; Centro")).isEqualTo("\"Loja; Centro\"");
        assertThat(CsvUtil.texto("Loja \"Sol\"")).isEqualTo("\"Loja \"\"Sol\"\"\"");
        assertThat(CsvUtil.texto("Normal")).isEqualTo("Normal");
        assertThat(CsvUtil.texto(null)).isEmpty();
    }

    @Test
    void deveFormatarDecimalComVirgula() {
        assertThat(CsvUtil.decimal(new BigDecimal("1234.5"))).isEqualTo("1234,50");
        assertThat(CsvUtil.decimal(BigDecimal.ZERO)).isEqualTo("0,00");
        assertThat(CsvUtil.decimal(null)).isEmpty();
    }

    @Test
    void deveMontarArquivoComBomECrlf() {
        byte[] bytes = CsvUtil.montar(List.of("A", "B"), List.of(List.of("1", "2")));
        String texto = new String(bytes, StandardCharsets.UTF_8);

        assertThat(texto).isEqualTo("﻿A;B\r\n1;2\r\n");
    }
}
