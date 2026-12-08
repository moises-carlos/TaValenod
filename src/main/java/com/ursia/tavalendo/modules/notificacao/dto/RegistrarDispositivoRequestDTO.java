package com.ursia.tavalendo.modules.notificacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Registro de um dispositivo do app Expo para receber push.
 *
 * @param tokenExpo valor retornado por {@code getExpoPushTokenAsync}, ex.: {@code ExponentPushToken[xxxx]}
 * @param plataforma opcional, ex.: ios ou android
 */
public record RegistrarDispositivoRequestDTO(
        @NotBlank(message = "O token do dispositivo é obrigatório.")
        @Size(max = 200, message = "Token do dispositivo muito longo.")
        @Pattern(regexp = "^(Exponent|Expo)PushToken\\[[^\\]\\s]+\\]$",
                message = "Token inválido. Use o ExpoPushToken retornado pelo Expo.")
        String tokenExpo,

        @Size(max = 30, message = "A plataforma deve ter no máximo 30 caracteres.")
        String plataforma
) {
}
