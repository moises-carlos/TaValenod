package com.ursia.tavalendo.modules.produto.service;

import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import com.ursia.tavalendo.modules.produto.dto.ImportacaoProdutosResponseDTO;
import com.ursia.tavalendo.modules.produto.dto.ImportacaoProdutosResponseDTO.ErroLinha;
import com.ursia.tavalendo.modules.produto.dto.ProdutoRequestDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Importa produtos em lote a partir de um CSV (separador ponto e vírgula ou vírgula).
 * Colunas obrigatórias: nome, quantidade, dataValidade. Opcionais: categoria, codigoBarras,
 * lote, precoCusto, precoVenda. Datas em yyyy-MM-dd ou dd/MM/yyyy; decimais com ponto ou vírgula.
 * A importação é tudo ou nada: o arquivo inteiro é validado antes e, se alguma linha tiver erro,
 * nenhum produto é gravado (assim reenviar o arquivo corrigido não duplica produtos).
 */
@Service
@RequiredArgsConstructor
public class ImportacaoProdutoService {

    /** Limite de linhas de dados por arquivo. */
    public static final int MAXIMO_LINHAS = 1000;

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Map<String, String> ALIAS_COLUNAS = Map.of(
            "validade", "datavalidade",
            "codigo", "codigobarras",
            "codigodebarras", "codigobarras",
            "ean", "codigobarras",
            "custo", "precocusto",
            "venda", "precovenda"
    );

    private final ProdutoService produtoService;
    private final Validator validator;

    @Transactional
    public ImportacaoProdutosResponseDTO importar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraNegocioException("Envie um arquivo CSV com os produtos.");
        }

        List<String> linhas = lerLinhas(arquivo);
        if (linhas.isEmpty()) {
            throw new RegraNegocioException("O arquivo está vazio.");
        }
        if (linhas.size() - 1 > MAXIMO_LINHAS) {
            throw new RegraNegocioException("O arquivo excede o limite de " + MAXIMO_LINHAS + " linhas de dados.");
        }

        char separador = linhas.get(0).contains(";") ? ';' : ',';
        Map<String, Integer> colunas = mapearColunas(dividir(linhas.get(0), separador));
        for (String obrigatoria : List.of("nome", "quantidade", "datavalidade")) {
            if (!colunas.containsKey(obrigatoria)) {
                throw new RegraNegocioException("Coluna obrigatória ausente no cabeçalho: " + obrigatoria + ".");
            }
        }

        List<ErroLinha> erros = new ArrayList<>();
        List<ProdutoRequestDTO> validos = new ArrayList<>();
        for (int i = 1; i < linhas.size(); i++) {
            int numeroLinha = i + 1;
            try {
                ProdutoRequestDTO dto = montarProduto(dividir(linhas.get(i), separador), colunas);
                String violacoes = validator.validate(dto).stream()
                        .map(ConstraintViolation::getMessage)
                        .sorted()
                        .collect(Collectors.joining(" "));
                if (!violacoes.isEmpty()) {
                    erros.add(new ErroLinha(numeroLinha, violacoes));
                    continue;
                }
                validos.add(dto);
            } catch (IllegalArgumentException e) {
                erros.add(new ErroLinha(numeroLinha, e.getMessage()));
            }
        }
        int totalLinhas = linhas.size() - 1;
        if (!erros.isEmpty()) {
            return new ImportacaoProdutosResponseDTO(totalLinhas, 0, erros);
        }
        int importados = produtoService.cadastrarEmLote(validos);
        return new ImportacaoProdutosResponseDTO(totalLinhas, importados, erros);
    }

    private List<String> lerLinhas(MultipartFile arquivo) {
        List<String> linhas = new ArrayList<>();
        try (BufferedReader leitor = new BufferedReader(
                new InputStreamReader(arquivo.getInputStream(), StandardCharsets.UTF_8))) {
            String linha;
            while ((linha = leitor.readLine()) != null) {
                if (linhas.isEmpty() && linha.startsWith("﻿")) {
                    linha = linha.substring(1);
                }
                if (!linha.isBlank()) {
                    linhas.add(linha);
                }
            }
        } catch (IOException e) {
            throw new RegraNegocioException("Não foi possível ler o arquivo enviado.");
        }
        return linhas;
    }

    private Map<String, Integer> mapearColunas(List<String> cabecalho) {
        Map<String, Integer> colunas = new HashMap<>();
        for (int i = 0; i < cabecalho.size(); i++) {
            String nome = normalizar(cabecalho.get(i));
            colunas.putIfAbsent(ALIAS_COLUNAS.getOrDefault(nome, nome), i);
        }
        return colunas;
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replaceAll("[^a-z]", "");
    }

    private ProdutoRequestDTO montarProduto(List<String> campos, Map<String, Integer> colunas) {
        return new ProdutoRequestDTO(
                texto(campos, colunas, "nome"),
                texto(campos, colunas, "categoria"),
                texto(campos, colunas, "codigobarras"),
                texto(campos, colunas, "lote"),
                inteiro(texto(campos, colunas, "quantidade")),
                data(texto(campos, colunas, "datavalidade")),
                decimal(texto(campos, colunas, "precocusto"), "preço de custo"),
                decimal(texto(campos, colunas, "precovenda"), "preço de venda")
        );
    }

    private String texto(List<String> campos, Map<String, Integer> colunas, String coluna) {
        Integer indice = colunas.get(coluna);
        if (indice == null || indice >= campos.size()) {
            return null;
        }
        String valor = campos.get(indice).trim();
        return valor.isEmpty() ? null : valor;
    }

    private Integer inteiro(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return Integer.valueOf(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Quantidade inválida: " + valor + ".");
        }
    }

    private LocalDate data(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return valor.contains("/") ? LocalDate.parse(valor, DATA_BR) : LocalDate.parse(valor);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data de validade inválida: " + valor + " (use yyyy-MM-dd ou dd/MM/yyyy).");
        }
    }

    private BigDecimal decimal(String valor, String descricao) {
        if (valor == null) {
            return null;
        }
        try {
            // "1.234,50" (pt-BR) vira "1234.50"; "12.5" permanece.
            String normalizado = valor.contains(",") ? valor.replace(".", "").replace(',', '.') : valor;
            return new BigDecimal(normalizado);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor inválido para " + descricao + ": " + valor + ".");
        }
    }

    /** Divide uma linha CSV respeitando campos entre aspas e aspas duplicadas como escape. */
    private List<String> dividir(String linha, char separador) {
        List<String> campos = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean entreAspas = false;
        for (int i = 0; i < linha.length(); i++) {
            char c = linha.charAt(i);
            if (c == '"') {
                if (entreAspas && i + 1 < linha.length() && linha.charAt(i + 1) == '"') {
                    atual.append('"');
                    i++;
                } else {
                    entreAspas = !entreAspas;
                }
            } else if (c == separador && !entreAspas) {
                campos.add(atual.toString());
                atual.setLength(0);
            } else {
                atual.append(c);
            }
        }
        campos.add(atual.toString());
        return campos;
    }
}
