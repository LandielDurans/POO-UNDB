# FuelFinder — Guia de contas: perfil, sessões, administração e recuperação de senha

> **Status:** desenvolvimento · **Referência:** branches `feat/account-administration` (Etapa 38) e `feat/password-recovery` (Etapa 39) · **Atualizado em:** 19/11/2026  
> **Contrato HTTP:** `docs/openapi/identity-v1.yaml` · **Migrações:** `V8__create_identity_account_events.sql`, `V9__create_password_reset_tokens.sql`

A Etapa 38 completa o módulo `identity`. O usuário edita o próprio nome e cuida das próprias sessões. A administração encontra contas, promove ou rebaixa ADMIN e bloqueia ou desbloqueia contas. Toda alteração fica registrada na auditoria.

A Etapa 39 acrescenta a recuperação de senha por e-mail (seção 8).

## 1. Rotas

| Quem | Rota | O quê |
| --- | --- | --- |
| Usuário logado | `PATCH /api/v1/users/me` | Troca o próprio nome (2.51) |
| Usuário logado | `GET /api/v1/users/me/sessions` | Lista as próprias sessões ativas (2.4) |
| Usuário logado | `DELETE /api/v1/users/me/sessions/{sessionId}` | Encerra uma sessão específica |
| ADMIN | `GET /api/v1/admin/users?q=&status=&role=&page=&size=` | Busca contas por nome ou e-mail |
| ADMIN | `GET /api/v1/admin/users/{id}` | Uma conta |
| ADMIN | `POST /api/v1/admin/users/{id}/block` | Bloqueia a conta (2.5) |
| ADMIN | `DELETE /api/v1/admin/users/{id}/block` | Desbloqueia a conta |
| ADMIN | `GET /api/v1/admin/users/{id}/events?page=&size=` | Auditoria da conta (2.54, 2.55) |
| SUPER_ADMIN | `PUT /api/v1/admin/users/{id}/admin-role` | Promove a ADMIN (2.2) |
| SUPER_ADMIN | `DELETE /api/v1/admin/users/{id}/admin-role` | Rebaixa de ADMIN |

O SUPER_ADMIN também tem o papel ADMIN, então usa todas as rotas da tabela.

As respostas de busca, detalhe e auditoria vêm com `Cache-Control: no-store`, porque trazem dados pessoais.

## 2. Perfil e sessões do usuário

**Nome:**

```http
PATCH /api/v1/users/me
Authorization: Bearer <access token>
Content-Type: application/json

{ "name": "Maria Oliveira" }
```

- De 2 a 100 caracteres, sem os espaços das pontas. Fora disso: `400`.
- E-mail e papéis não mudam por aqui.
- A troca fica na auditoria, com o nome anterior e o novo. Mandar o mesmo nome não gera registro.
- A foto do perfil (2.51) depende do armazenamento de arquivos e fica para a etapa das fotos.

**Sessões:** cada login abre uma sessão, uma por navegador ou aparelho.

- `GET /api/v1/users/me/sessions` lista as ativas, com criação, última renovação e expiração.
- `current: true` marca a sessão do token que fez a requisição.
- Não guardamos IP nem dados do aparelho (2.56). Para o usuário reconhecer cada sessão, o frontend pode mostrar as datas.
- `DELETE /api/v1/users/me/sessions/{sessionId}` encerra uma sessão. O token dela passa a receber `401` na hora.
- Encerrar a própria sessão atual também vale e equivale a um logout.
- Sessão de outra pessoa, já encerrada ou inexistente: `404 SESSION_NOT_FOUND`, sem revelar se ela existe.

## 3. Administração de contas

### 3.1 Busca

- `q` procura no nome e no e-mail, sem diferenciar maiúsculas. `%` e `_` são texto comum, não curingas.
- `status` filtra por `PENDING_VERIFICATION`, `ACTIVE` ou `BLOCKED`. `role` filtra por papel.
- Ordem: das contas mais novas para as mais antigas. `size` vai de 1 a 100.
- Contas excluídas não aparecem: não têm mais nome real nem e-mail.

### 3.2 Papel ADMIN (2.2)

- **Só o SUPER_ADMIN** promove e rebaixa. Um ADMIN comum recebe `403 ACCESS_DENIED`, pela regra de segurança, antes de chegar ao serviço.
- O papel do SUPER_ADMIN não pode ser alterado por ninguém: `403 ACCOUNT_ACTION_NOT_ALLOWED`.
- **Promover:**
  - só conta `ACTIVE`;
  - gerente de posto não pode ser ADMIN, pela separação de funções (a mesma regra da Etapa 35, no sentido inverso). É preciso encerrar o vínculo de gerente antes. Caso contrário: `409 INVALID_ACCOUNT_STATE`;
  - o novo papel chega na próxima renovação do token ou no próximo login, porque o refresh relê os papéis.
- **Rebaixar:** todas as sessões da conta caem na hora (2.4). Funciona também com a conta bloqueada: retirar privilégio nunca depende do status.
- As duas operações são idempotentes. Repetir não gera nova auditoria.

### 3.3 Bloqueio (2.5)

```http
POST /api/v1/admin/users/{id}/block
Content-Type: application/json

{ "reason": "SPAM", "note": "Comentários repetidos" }
```

- **Motivos:** `ABUSIVE_BEHAVIOR`, `SPAM`, `FRAUD`, `SECURITY_RISK` e `OTHER`. `OTHER` exige `note`, com até 300 caracteres.
- **Efeito:** todas as sessões caem na hora. Novos logins recebem `403 ACCOUNT_BLOCKED`.
- **Quem bloqueia quem:**

| Ator | Usuário comum | Gerente de posto | ADMIN | SUPER_ADMIN | A própria conta |
| --- | --- | --- | --- | --- | --- |
| ADMIN | ✅ | ✅ | ❌ | ❌ | ❌ |
| SUPER_ADMIN | ✅ | ✅ | ✅ | — | ❌ |

- A regra fica no domínio (`User.canBeModeratedBy`) e o serviço a transforma em `403 ACCOUNT_ACTION_NOT_ALLOWED`.
- Bloquear conta já bloqueada, ou conta ainda não verificada: `409 INVALID_ACCOUNT_STATE`. O mesmo vale para desbloquear conta que não está bloqueada.
- Bloquear um gerente não encerra o vínculo dele com o posto. Para outra pessoa operar o posto, o ADMIN substitui o gerente pela rota da Etapa 35.

### 3.4 Auditoria (2.54, 2.55)

`GET /api/v1/admin/users/{id}/events` devolve, da mais recente para a mais antiga:

- `ADMIN_GRANTED` e `ADMIN_REVOKED`;
- `BLOCKED`, com `reason` e `note`, e `UNBLOCKED`;
- `NAME_CHANGED`, com `previousValue` e `newValue`.

Cada linha traz `actorId`, quem fez a alteração. As linhas nunca são apagadas e continuam disponíveis mesmo se a conta for excluída depois (2.53).

## 4. Erros

| HTTP | `code` | Quando |
| --- | --- | --- |
| 400 | — | Nome inválido, motivo ausente, `OTHER` sem `note`, paginação inválida |
| 403 | `ACCESS_DENIED` | Papel insuficiente para a rota (por exemplo, ADMIN em `admin-role`) |
| 403 | `ACCOUNT_ACTION_NOT_ALLOWED` | O ator não pode alterar esta conta |
| 404 | `USER_NOT_FOUND` | Conta inexistente ou excluída |
| 404 | `SESSION_NOT_FOUND` | Sessão que não é sua ou não está ativa |
| 409 | `INVALID_ACCOUNT_STATE` | Conta fora do estado exigido |

## 5. Organização (hexagonal)

| Camada | Classe | Papel |
| --- | --- | --- |
| Domínio | `User` | `block` e `unblock` com o ator, `canBeModeratedBy`, `grantAdminRole` recusando gerente, `revokeAdminRole` aceitando conta bloqueada |
| Domínio | `BlockReason` | Motivos do bloqueio |
| Aplicação | `AdministerAccountsUseCase` / `AccountAdministrationService` | Busca, papel ADMIN, bloqueio e auditoria |
| Aplicação | `ManageOwnAccountUseCase` / `OwnAccountService` | Nome e sessões do próprio usuário |
| Aplicação | `AccountDirectory` (porta de saída) | Busca, trava da conta e auditoria |
| Adapter | `AccountDirectoryPersistenceAdapter` | JDBC: busca paginada, `SELECT ... FOR UPDATE` e `identity_account_events` |
| Adapter | `SessionPersistenceAdapter` | Ganhou `activeFor` e `revokeOwned` |
| Config | `TransactionalAdministerAccountsUseCase`, `TransactionalManageOwnAccountUseCase` | Uma transação por operação |
| Web | `AdminUserController`, `UserSessionController`, `UserProfileController` | Rotas HTTP |

**Concorrência:** cada alteração trava a linha da conta (`SELECT ... FOR UPDATE`) antes de ler. Dois ADMINs agindo ao mesmo tempo não sobrepõem o trabalho um do outro. A trava, o papel ou status (JPA), a auditoria e a revogação das sessões (JDBC) entram na mesma transação.

**Ator relido do banco:** o serviço confere papel e status de quem age no banco, não no token. Um ADMIN rebaixado agora há pouco já não consegue agir, mesmo com um token anterior.

## 6. Modelo de dados

| Tabela | Papel |
| --- | --- |
| `identity_account_events` (V8) | Auditoria das contas: conta, ator, ação, motivo, observação, valores anterior e novo, data |

As CHECKs do banco repetem as regras: só `BLOCKED` tem motivo, `OTHER` exige observação e `NAME_CHANGED` exige os dois nomes.

## 7. Testes

```bash
./mvnw -Dtest='UserTest,AccountAdministrationServiceTest,OwnAccountServiceTest,AccountAdministrationIntegrationTest' test
```

- **`UserTest`:** a tabela de quem bloqueia quem, o bloqueio com ator, gerente que não pode virar ADMIN e o rebaixamento de conta bloqueada.
- **`AccountAdministrationServiceTest`:** trava antes de gravar, auditoria, idempotência, só o SUPER_ADMIN mexe no papel ADMIN, sessões encerradas no rebaixamento e no bloqueio, `OTHER` sem observação, paginação.
- **`OwnAccountServiceTest`:** troca de nome com auditoria, mesmo nome sem registro, nome inválido, sessão só do próprio usuário.
- **`AccountAdministrationIntegrationTest`** (PostGIS real, HTTP):
  - SUPER_ADMIN busca, promove, e o papel chega no refresh;
  - ADMIN comum recebe `403` no `admin-role`;
  - o rebaixado perde a sessão na hora;
  - ninguém altera o SUPER_ADMIN, e gerente não vira ADMIN;
  - bloqueio derruba a sessão e recusa o login, com auditoria do bloqueio e do desbloqueio;
  - ADMIN não bloqueia outro ADMIN, e usuário comum não entra nas rotas;
  - troca de nome auditada;
  - lista de sessões com `current`, encerramento de uma só e `404` para sessão alheia.

## 8. Recuperação de senha (Etapa 39, spec 2.3)

### 8.1 Rotas

As duas são públicas.

| Rota | O quê |
| --- | --- |
| `POST /api/v1/auth/password-reset` | Pede o link por e-mail. Corpo: `{ "email": "..." }` |
| `POST /api/v1/auth/password-reset/confirm` | Define a nova senha. Corpo: `{ "token": "...", "newPassword": "..." }` |

### 8.2 Fluxo

1. A tela "Esqueci minha senha" do frontend envia o e-mail para `POST /api/v1/auth/password-reset`.
2. A resposta é sempre `202`, com ou sem conta para aquele e-mail. Assim a rota não revela quem tem cadastro (enumeração de contas).
3. Em segundo plano, se o e-mail for de uma conta `ACTIVE` com senha, o backend envia um e-mail com o link `<PASSWORD_RESET_LINK_BASE_URL>?token=<token>`.
4. A página do frontend lê o `token` da URL e envia `token` e `newPassword` para `POST /api/v1/auth/password-reset/confirm`.
5. Resposta `204`: a senha mudou, todas as sessões da conta foram encerradas e o usuário entra de novo com a senha nova.

Em dev o e-mail não sai da máquina: ele aparece no Mailpit, em `http://localhost:8025`.

### 8.3 Regras

- **Validade:** 30 minutos, uso único.
- **Um link por vez:** pedir de novo revoga o link anterior.
- **Intervalo mínimo:** no máximo um e-mail a cada 2 minutos por conta. Um pedido dentro do intervalo também recebe `202`, mas não gera e-mail. Isso evita encher a caixa de alguém.
- **Quem recebe:** só conta `ACTIVE` com senha local. Conta pendente precisa verificar o e-mail antes; conta bloqueada não recupera o acesso por aqui, nem com um link emitido antes do bloqueio.
- **Senha fraca** (fora de 8 a 128 caracteres): `400`, e o link continua valendo.
- **Token desconhecido, expirado, já usado ou substituído:** `400 INVALID_PASSWORD_RESET_TOKEN`, com a mesma mensagem em todos os casos.
- **Sessões:** a troca encerra todas. Quem tinha roubado uma sessão perde o acesso junto com a senha antiga.
- **Auditoria:** a troca entra em `identity_account_events` como `PASSWORD_RESET`.

### 8.4 Segurança e decisões

- **Só o SHA-256 do token** fica no banco, como na verificação de e-mail. O token bruto existe apenas no e-mail.
- **Segundo plano:** o pedido roda numa fila própria (`AsyncRequestPasswordResetUseCase`). A resposta sai na hora, com o mesmo tempo para e-mail com ou sem conta, e uma falha do SMTP não vira erro para o cliente.
  - A fila tem 2 threads e até 100 pedidos. Cheia, o pedido é descartado e registrado no log, sem o e-mail.
  - Um pedido ainda na fila se perde se a aplicação parar. Basta pedir de novo; por isso não foi usada a outbox durável da verificação.
- **Transações:** emitir o token (com a trava da conta e o intervalo mínimo) é uma transação, e o envio acontece depois dela, fora. A troca de senha é uma transação: consumir o token, gravar a senha, revogar os links pendentes e as sessões e auditar. Se algo falhar, nada vale e o link continua válido.
- **Consumo atômico:** o token é consumido por um único `UPDATE ... RETURNING`. Dois envios simultâneos do mesmo link não trocam a senha duas vezes.
- **Ainda não há limite por IP.** O intervalo por conta protege a caixa de e-mail do usuário; um limite de requisições por IP fica para quando houver essa infraestrutura.

### 8.5 Configuração

| Propriedade | Variável | Padrão |
| --- | --- | --- |
| `app.identity.password-reset.link-base-url` | `PASSWORD_RESET_LINK_BASE_URL` | `http://localhost:3000/redefinir-senha` |
| `app.identity.password-reset.token-ttl` | — | `PT30M` |
| `app.identity.password-reset.min-interval` | — | `PT2M` |

O remetente é o mesmo do e-mail de verificação (`MAIL_FROM`). Em produção, use SMTP com TLS e um link com HTTPS.

**Para o frontend:** a página `/redefinir-senha` ainda não existe. Ela precisa ler o `token` da URL e chamar a rota de confirmação.

### 8.6 Organização

| Camada | Classe | Papel |
| --- | --- | --- |
| Aplicação | `PreparePasswordResetService` | Confere a conta e o intervalo e emite o token |
| Aplicação | `RequestPasswordResetService` | Prepara e depois envia o e-mail |
| Aplicação | `ResetPasswordService` | Valida a senha, consome o token, grava a senha, encerra as sessões e audita |
| Adapter | `PasswordResetTokenPersistenceAdapter` | JDBC em `identity_password_reset_tokens` |
| Adapter | `SmtpPasswordResetEmailSender` | O e-mail em texto, com o link e a validade em horário de Brasília |
| Config | `AsyncRequestPasswordResetUseCase` | A fila em segundo plano |
| Config | `TransactionalPreparePasswordResetUseCase`, `TransactionalResetPasswordUseCase` | As transações |
| Web | `AuthPasswordResetController` | As duas rotas |

### 8.7 Testes

```bash
./mvnw -Dtest='PasswordResetServicesTest,PasswordResetFlowIntegrationTest' test
```

- **`PasswordResetServicesTest`:** token de 30 minutos só para conta ativa com senha, o intervalo de 2 minutos no limite exato, troca com sessões encerradas e auditoria, senha fraca sem consumir o token, token desconhecido e conta bloqueada.
- **`PasswordResetFlowIntegrationTest`** (PostgreSQL e Mailpit reais):
  - pedido, e-mail, link e nova senha;
  - só o digest no banco;
  - sessão antiga com `401` e só a senha nova entrando;
  - link de uso único;
  - mesma resposta para e-mail sem conta, e sem segundo e-mail dentro de 2 minutos;
  - link substituído por um pedido novo;
  - conta bloqueada sem recuperar o acesso, com o link intacto.
