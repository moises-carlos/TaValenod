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

/**
 * Dispositivo (instalação do app Expo) de um usuário, identificado pelo ExpoPushToken.
 * O mesmo token pertence a um único usuário por vez.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "dispositivos_push")
public class DispositivoPush {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "token_expo", nullable = false, length = 200, unique = true)
    private String tokenExpo;

    @Column(length = 30)
    private String plataforma;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;
}
