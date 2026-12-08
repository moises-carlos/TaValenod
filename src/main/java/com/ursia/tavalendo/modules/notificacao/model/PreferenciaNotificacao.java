package com.ursia.tavalendo.modules.notificacao.model;

import com.ursia.tavalendo.modules.usuario.model.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.time.LocalTime;

/**
 * Preferências de alerta de um usuário: canais ativos, horário do resumo diário,
 * se produtos em ATENCAO entram no resumo e o chat do Telegram vinculado (se houver).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "preferencias_notificacao")
public class PreferenciaNotificacao {

    public static final LocalTime HORARIO_PADRAO = LocalTime.of(8, 0);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Column(name = "canal_push", nullable = false)
    @Builder.Default
    private boolean canalPush = true;

    @Column(name = "canal_telegram", nullable = false)
    @Builder.Default
    private boolean canalTelegram = false;

    @Column(name = "incluir_atencao", nullable = false)
    @Builder.Default
    private boolean incluirAtencao = false;

    @Column(name = "horario_envio", nullable = false)
    @Builder.Default
    private LocalTime horarioEnvio = HORARIO_PADRAO;

    @Column(name = "telegram_chat_id", unique = true)
    private Long telegramChatId;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    public boolean telegramVinculado() {
        return telegramChatId != null;
    }
}
