# FuelFinder — Guia de contas: perfil, sessões e administração

> **Status:** desenvolvimento · **Referência:** branch `feat/account-administration` (Etapa 38) · **Atualizado em:** 19/11/2026  
> **Contrato HTTP:** `docs/openapi/identity-v1.yaml` · **Migração:** `V8__create_identity_account_events.sql`

A Etapa 38 completa o módulo `identity`. O usuário edita o próprio nome e cuida das próprias sessões. A administração encontra contas, promove ou rebaixa ADMIN e bloqueia ou desbloqueia contas. Toda alteração fica registrada na auditoria.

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
