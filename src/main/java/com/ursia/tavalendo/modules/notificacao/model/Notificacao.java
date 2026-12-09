package com.ursia.tavalendo.modules.notificacao.model;

import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Notificação enviada pelo ADMIN a uma loja. Um envio a várias lojas gera uma notificação por
 * loja, todas com o mesmo {@code lote}. Quem recebe fica em {@link NotificacaoDestinatario}.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "notificacoes")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estabelecimento_id", nullable = false)
    private Estabelecimento estabelecimento;

    @Column(nullable = false, length = 36)
    private String lote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoriaNotificacao categoria;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoNotificacao tipo;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(nullable = false, length = 4000)
    private String mensagem;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "notificacao_produtos", joinColumns = @JoinColumn(name = "notificacao_id"))
    @Column(name = "produto_id", nullable = false)
    @Builder.Default
    private Set<Long> produtoIds = new LinkedHashSet<>();

    @Column(name = "enviado_por_id")
    private Long enviadoPorId;

    @Column(name = "enviado_por_email", nullable = false, length = 150)
    private String enviadoPorEmail;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;
}
