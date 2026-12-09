package com.ursia.tavalendo.modules.notificacao.model;

import com.ursia.tavalendo.modules.usuario.model.Usuario;
import jakarta.persistence.Column;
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

/** Um usuário que recebeu uma notificação: leitura na caixa de entrada e entrega por canal. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "notificacao_destinatarios")
public class NotificacaoDestinatario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notificacao_id", nullable = false)
    private Notificacao notificacao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "lida_em")
    private LocalDateTime lidaEm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_push", nullable = false, length = 20)
    @Builder.Default
    private StatusEntrega statusPush = StatusEntrega.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_telegram", nullable = false, length = 20)
    @Builder.Default
    private StatusEntrega statusTelegram = StatusEntrega.PENDENTE;
}
