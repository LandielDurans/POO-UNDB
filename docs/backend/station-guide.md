# FuelFinder — Guia do módulo Station (postos)

> **Status:** desenvolvimento · **Referência:** Etapa 33 (cadastro) e Etapa 35 (gerentes, branch `feat/station-managers-and-prices`) · **Atualizado em:** 05/11/2026  
> **Contrato HTTP:** `docs/openapi/station-v1.yaml` · **Migrações:** `V3__create_station_schema.sql`, `V4__create_station_managers.sql`

O módulo cadastra os postos do FuelFinder em base própria (sem depender do Google Maps), com localização no PostGIS, busca por texto para visitantes e busca por proximidade para usuários logados.

## 1. O que funciona

| Funcionalidade | Quem | Rota |
| --- | --- | --- |
| Buscar postos por nome, endereço ou cidade | Visitante | `GET /api/v1/stations?q=&page=&size=` |
| Ver um posto | Visitante | `GET /api/v1/stations/{id}` |
| Postos próximos, com distância | Usuário logado | `GET /api/v1/stations/nearby?latitude=&longitude=&radiusKm=&limit=` |
| Cadastrar posto | ADMIN | `POST /api/v1/admin/stations` |
| Alterar dados estruturais | ADMIN | `PUT /api/v1/admin/stations/{id}` |
| Fechar temporariamente / reabrir | ADMIN | `POST` / `DELETE /api/v1/admin/stations/{id}/temporary-closure` |
| Inativar | ADMIN | `POST /api/v1/admin/stations/{id}/inactivation` |
| Buscar e ver postos, inclusive inativos | ADMIN | `GET /api/v1/admin/stations`, `GET /api/v1/admin/stations/{id}` |
| Ver, vincular ou substituir o gerente | ADMIN | `GET` / `PUT /api/v1/admin/stations/{id}/manager` |
| Remover o gerente | ADMIN | `POST /api/v1/admin/stations/{id}/manager/removal` |
| Ver o próprio posto | Gerente | `GET /api/v1/manager/station` |
| Fechar temporariamente / reabrir o próprio posto | Gerente | `POST` / `DELETE /api/v1/manager/station/temporary-closure` |
| Auditoria do próprio posto | Gerente | `GET /api/v1/manager/station/audit?page=&size=` |

Toda rota em `/api/v1/admin/**` exige o papel `ADMIN` (o SUPER_ADMIN também o tem), e toda rota em `/api/v1/manager/**` exige `STATION_MANAGER`: sem token `401 UNAUTHENTICATED`, com outro papel `403 ACCESS_DENIED`. Preços e disponibilidade de combustíveis estão em `docs/backend/fuel-guide.md`.

## 2. Regras de negócio

- **CNPJ** (2.10): aceita o formato numérico e o **alfanumérico** emitido pela Receita desde julho de 2026 (12 caracteres alfanuméricos + 2 dígitos verificadores), com ou sem pontuação. O dígito verificador é conferido. É **único entre postos ativos**, garantido por índice no banco: depois de inativar um posto, o CNPJ pode ser usado em um novo cadastro. Duplicado → `409 CNPJ_ALREADY_REGISTERED`.
- **Localização** (2.11): latitude e longitude informadas pelo ADMIN, guardadas como `geography(Point, 4326)` com índice GIST.
- **Horário** (2.41): um horário padrão para todos os dias — 24 horas ou uma faixa `opensAt`–`closesAt`, que pode passar da meia-noite (ex.: 18:00 às 02:00). A abertura é incluída e o fechamento não.
- **Situação de atendimento** (`operatingStatus`), calculada a cada consulta no fuso de São Luís (`STATION_TIMEZONE`, padrão `America/Fortaleza`):
  - `TEMPORARILY_CLOSED` se houver fechamento manual (2.42), com o motivo em `temporaryClosure.reason`;
  - senão `OPEN` ou `CLOSED` pelo horário.
- **Inativação lógica** (2.46): o posto nunca é apagado. Motivos: `PERMANENTLY_CLOSED`, `DUPLICATE_REGISTRATION`, `INVALID_INFORMATION`, `INTERDICTED` e `OTHER` (equivalentes a ENCERRADO_PERMANENTEMENTE, CADASTRO_DUPLICADO, INFORMACOES_INVALIDAS, INTERDICAO e OUTRO da especificação). `OTHER` exige observação. Posto inativo some da busca, da proximidade e do detalhe públicos (`404 STATION_NOT_FOUND`); o ADMIN continua vendo.
- Posto inativo não pode ser alterado, fechado nem reaberto → `409 INVALID_STATION_STATE`.
- **Concorrência:** cada posto tem `version`; se duas alterações partirem da mesma leitura, a segunda recebe `409 STATION_MODIFIED`.
- **Auditoria** (2.54): toda ação do ADMIN grava em `station_audit_events` quem (id do usuário), o quê (`CREATED`, `UPDATED`, `TEMPORARILY_CLOSED`, `REOPENED`, `INACTIVATED`), quando e o motivo, na mesma transação da alteração.

## 3. Gerentes de posto (2.6 a 2.8, 2.42, 2.55)

No MVP, o **ADMIN vincula o gerente direto**, pelo e-mail de uma conta existente. O fluxo formal de solicitação pelo próprio gerente fica para depois.

```http
PUT /api/v1/admin/stations/{id}/manager
Authorization: Bearer <token de ADMIN>
Content-Type: application/json

{ "email": "gerente@example.com" }
```

- **Quem pode ser gerente:** conta `ACTIVE` que não seja ADMIN nem SUPER_ADMIN (separação de funções) → senão `409 INVALID_MANAGER_ACCOUNT`; e-mail sem conta → `404 USER_NOT_FOUND`.
- **Um para um (2.7):** um gerente ativo por posto e um posto por gerente → `409 USER_ALREADY_MANAGES_STATION`. Índices únicos parciais no banco seguram a corrida.
- **Papel no token:** o vínculo concede o papel `STATION_MANAGER`. O gerente o recebe na **próxima renovação do token** (`POST /api/v1/auth/refresh`) ou no próximo login.
- **Substituição (2.8):** com o posto já vinculado, o mesmo `PUT` com outro e-mail exige `reason` (e `note` quando `OTHER`). Numa única transação, o vínculo antigo é encerrado, o gerente antigo perde o papel e **todas as sessões** (o token dele passa a dar `401` na hora) e o novo é vinculado. O posto não fica sem responsável no meio da troca.
- **Motivos de saída:** `DISMISSED` (desligamento), `FIRED` (demissão), `ROLE_CHANGE` (mudança de função), `REPLACED` (substituição do responsável), `OTHER` (exige observação) e `STATION_INACTIVATED` (automático).
- **Remoção:** `POST /api/v1/admin/stations/{id}/manager/removal` com `{"reason": "FIRED"}` → `204`. `REPLACED` e `STATION_INACTIVATED` não valem aqui.
- **Inativação:** inativar o posto encerra o vínculo ativo (`STATION_INACTIVATED`), retira o papel e revoga as sessões, na mesma transação.
- **Privacidade:** a identidade do gerente não é pública; só o ADMIN a vê em `GET /api/v1/admin/stations/{id}/manager`.
- **Histórico:** `station_managers` guarda todos os períodos (quem, de quando a quando, quem vinculou e encerrou, e o motivo), e `station_audit_events` registra `MANAGER_ASSIGNED`, `MANAGER_REPLACED` e `MANAGER_REMOVED`.

**Rotas do gerente:** a URL nunca leva o id do posto; ele vem do vínculo ativo de quem chama. Ter o papel sem vínculo ativo (por exemplo, removido há pouco e com token antigo) dá `403 NOT_A_STATION_MANAGER`.

- `GET /api/v1/manager/station`: o próprio posto.
- `POST` / `DELETE /api/v1/manager/station/temporary-closure`: fechamento temporário e reabertura sem aprovação (2.42), auditados com o gerente como autor.
- `GET /api/v1/manager/station/audit`: a trilha do posto, da mais recente para a mais antiga (tamanho de 1 a 100, padrão 20). Os eventos de combustíveis ficam em `/api/v1/manager/station/fuels/audit`.

## 4. Buscas

- **Texto:** `q` procura em nome, endereço e cidade, sem diferenciar maiúsculas nem acentos (`sao jose` encontra "Posto São José"); `%` e `_` são tratados como texto. Sem `q`, lista todos em ordem alfabética. Paginado: `page` a partir de 0, `size` de 1 a 50 (padrão 20). Resposta: `{items, page, size, total}`.
- **Proximidade** (2.12–2.14): só para usuário logado. Devolve postos ativos até `radiusKm` (padrão 5, máximo 50), do mais próximo ao mais distante, até `limit` resultados (padrão 20, máximo 50). `distanceMeters` é a distância em linha reta (geodésica), arredondada em metros; o trajeto pelas ruas, com instruções, está em `POST /api/v1/navigation/routes` (ver `docs/backend/navigation-guide.md`). **A posição do usuário não é gravada nem registrada em log.**

## 5. Exemplo: cadastro

```http
POST /api/v1/admin/stations
Authorization: Bearer <token de ADMIN>
Content-Type: application/json

{
  "name": "Posto Litorâneo",
  "cnpj": "11.222.333/0001-81",
  "brand": "Ipiranga",
  "street": "Av. Litorânea, 1000 - Calhau",
  "city": "São Luís",
  "state": "MA",
  "latitude": -2.4945,
  "longitude": -44.2470,
  "openingHours": { "alwaysOpen": false, "opensAt": "06:00", "closesAt": "22:00" }
}
```

Resposta `201`, com `Location: /api/v1/admin/stations/{id}` e o posto no corpo. Para posto 24 horas: `"openingHours": {"alwaysOpen": true}`. Sem bandeira: omitir `brand` ou enviar `null`.

## 6. Modelo de dados (V3, V4)

| Tabela | Papel |
| --- | --- |
| `station_stations` | Cadastro: nome, CNPJ, bandeira, endereço, `location` (geography), horário, status, fechamento temporário, inativação, `version` |
| `station_audit_events` | Auditoria das ações sobre cada posto (ADMIN e gerente) |
| `station_managers` (V4) | Histórico de gerentes: um período por linha, com início, fim, responsáveis e motivo |

A V3 cria as extensões `postgis` (se ainda não existir) e `unaccent`.

## 7. Testes

Na pasta `backend` (Docker ativo):

```bash
./mvnw -Dtest='CnpjTest,OpeningHoursTest,StationTest,StationServicesTest' test
./mvnw -Dtest=StationApiIntegrationTest test
./mvnw -Dtest='StationManagerServiceTest,StationManagementIntegrationTest' test
```

`StationApiIntegrationTest` usa PostGIS real e cobre: cadastro pelo ADMIN e busca pelo visitante (sem acento), proximidade com distâncias conferidas entre pontos reais de São Luís (124 m e 4,56 km; o posto a 5,7 km fica fora do raio de 5 km), visitante recebendo `401` na proximidade, usuário comum recebendo `403` nas rotas de admin, CNPJ duplicado e inválido, fechamento, reabertura e inativação com auditoria, reuso do CNPJ após inativação, alteração com horário que passa da meia-noite, conflito de versão e validação dos dados.

`StationManagementIntegrationTest` cobre:

- vínculo pelo e-mail, com o papel chegando na renovação do token;
- gerente fechando e reabrindo o próprio posto e consultando a auditoria;
- identidade do gerente fora da resposta pública;
- substituição sem motivo (`400`) e com motivo, com o token do antigo passando a dar `401` e ele perdendo o papel;
- conta já gerente, conta de ADMIN, e-mail desconhecido e inválido;
- remoção com motivos válidos e inválidos;
- inativação encerrando o vínculo e o papel.

Checklist de QA:

- Visitante busca por "sao luis" e encontra postos de "São Luís".
- Visitante chamando `/stations/nearby` → `401`; logado → lista ordenada por distância.
- USER chamando qualquer `/api/v1/admin/stations` → `403 ACCESS_DENIED`.
- Dois postos ativos com o mesmo CNPJ → `409`; CNPJ com dígito errado → `400`.
- Posto fechado temporariamente aparece como `TEMPORARILY_CLOSED` com o motivo; após reabrir, volta a `OPEN`/`CLOSED` pelo horário.
- Posto inativado some da busca pública e retorna `404`, mas o ADMIN ainda o vê.
- ADMIN vincula um gerente por e-mail → o gerente renova o token e `GET /api/v1/manager/station` mostra o posto.
- ADMIN substitui o gerente com motivo → o token do antigo dá `401`; sem motivo → `400`.
- USER chamando `/api/v1/manager/**` → `403 ACCESS_DENIED`.

## 8. Fora desta etapa

Solicitação formal para se tornar gerente (2.6), alterações cadastrais pedidas pelo gerente com aprovação do ADMIN (2.44), solicitação de cadastro de posto, fotos e avaliação média ficam para depois. Preços: `docs/backend/fuel-guide.md`. Rotas por ruas: `docs/backend/navigation-guide.md`.
