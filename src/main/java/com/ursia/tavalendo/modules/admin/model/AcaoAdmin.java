package com.ursia.tavalendo.modules.admin.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Registro imutável de uma ação do ADMIN (auditoria). Guarda ids soltos, sem chave estrangeira,
 * para o histórico sobreviver à exclusão ou anonimização do que foi alterado.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "acoes_admin")
public class AcaoAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Quem fez a ação; nulo quando veio de um processo do sistema. */
    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "usuario_email", nullable = false, length = 150)
    private String usuarioEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoAcaoAdmin acao;

    @Enumerated(EnumType.STRING)
    @Column(name = "alvo_tipo", nullable = false, length = 30)
    private AlvoAcaoAdmin alvoTipo;

    @Column(name = "alvo_id")
    private Long alvoId;

    /** Loja afetada, quando houver: permite filtrar o histórico por loja. */
    @Column(name = "estabelecimento_id")
    private Long estabelecimentoId;

    @Column(length = 500)
    private String detalhes;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;
}
