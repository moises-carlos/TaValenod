package com.ursia.tavalendo.modules.admin.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Lembrete de cobrança já enviado a uma loja. A etapa é {@code ANTES}, {@code HOJE} ou
 * {@code ATRASO_<dias>}; a combinação loja + vencimento + etapa é única.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lembretes_assinatura")
public class LembreteAssinatura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estabelecimento_id", nullable = false)
    private Long estabelecimentoId;

    @Column(nullable = false)
    private LocalDate vencimento;

    @Column(nullable = false, length = 20)
    private String etapa;

    @Column(nullable = false)
    private int destinatarios;

    @Column(name = "enviado_em", nullable = false)
    private LocalDateTime enviadoEm;
}
