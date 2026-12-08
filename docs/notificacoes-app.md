# Contrato de notificações para o app (Expo)

Todos os endpoints exigem `Authorization: Bearer <accessToken>` e usam o envelope
`{ dados, mensagem, status, timestamp }`. Prefixo: `/api/v1`.

## 1. Registrar o dispositivo (push)

Chame após o login e sempre que o token mudar. É idempotente; se o aparelho trocar de conta,
o token passa para o usuário logado.

```ts
import * as Notifications from 'expo-notifications';

const { status } = await Notifications.requestPermissionsAsync();
if (status === 'granted') {
  const { data: tokenExpo } = await Notifications.getExpoPushTokenAsync({ projectId });
  await api.post('/dispositivos', { tokenExpo, plataforma: Platform.OS });
}
```

`POST /dispositivos` — `{ "tokenExpo": "ExponentPushToken[...]", "plataforma": "android" }`

- 400 se o token não tiver o formato `ExponentPushToken[...]` / `ExpoPushToken[...]`.
- Requer dispositivo físico. Android em build de produção exige credenciais FCM no Expo; iOS exige conta Apple Developer.

No logout, remova o aparelho (assim a conta anterior para de receber push nele):

`DELETE /dispositivos` — `{ "tokenExpo": "ExponentPushToken[...]" }`

## 2. Preferências

`GET /notificacoes/preferencias`
```json
{ "canalPush": true, "canalTelegram": false, "incluirAtencao": false,
  "horarioEnvio": "08:00:00", "telegramVinculado": false, "dispositivosRegistrados": 1 }
```

`PUT /notificacoes/preferencias`
```json
{ "canalPush": true, "canalTelegram": false, "incluirAtencao": true, "horarioEnvio": "08:30" }
```
- `horarioEnvio` em `HH:mm`, fuso `America/Recife`.
- `incluirAtencao`: se `true`, produtos em ATENCAO entram no resumo (padrão: só VENCIDO e CRITICO).
- `canalTelegram: true` sem Telegram vinculado retorna 422.

## 3. Vincular o Telegram

1. `POST /notificacoes/telegram/vinculo` retorna `{ codigo, expiraEm, botUsername, instrucao }`.
2. Mostre o código ao usuário (válido por 10 minutos, uso único). Ele envia ao bot: `/vincular CODIGO`.
3. Faça `GET /notificacoes/preferencias` até `telegramVinculado` ser `true` (ou ao voltar ao app).

`DELETE /notificacoes/telegram/vinculo` desvincula (o usuário também pode enviar `/desvincular` ao bot).

## 4. Testar

`POST /notificacoes/teste` envia uma mensagem pelos canais ativos e retorna
`{ "enviados": ["PUSH"], "falhas": ["TELEGRAM"] }`.

## 5. Notificação recebida (push)

O resumo diário chega no horário configurado, uma vez por dia, e só se houver algo a avisar.
O campo `data` da notificação permite abrir a tela de alertas:

```json
{ "tipo": "resumo_diario", "vencidos": 2, "criticos": 3, "atencao": 0 }
```

```ts
Notifications.addNotificationResponseReceivedListener(r => {
  if (r.notification.request.content.data?.tipo === 'resumo_diario') navigation.navigate('Alertas');
});
```

A tela de alertas usa `GET /produtos/alertas`.
