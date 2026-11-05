# FuelFinder — Guia do módulo Station (postos)

> **Status:** desenvolvimento · **Referência:** branch `feat/station-registry` (Etapa 33) · **Atualizado em:** 03/11/2026  
> **Contrato HTTP:** `docs/openapi/station-v1.yaml` · **Migração:** `V3__create_station_schema.sql`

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

Toda rota em `/api/v1/admin/**` exige o papel `ADMIN` (o SUPER_ADMIN também o tem): sem token `401 UNAUTHENTICATED`, com outro papel `403 ACCESS_DENIED`. O fechamento temporário pelo gerente entra na Etapa 35, quando o gerente for vinculado ao posto.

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

## 3. Buscas

- **Texto:** `q` procura em nome, endereço e cidade, sem diferenciar maiúsculas nem acentos (`sao jose` encontra "Posto São José"); `%` e `_` são tratados como texto. Sem `q`, lista todos em ordem alfabética. Paginado: `page` a partir de 0, `size` de 1 a 50 (padrão 20). Resposta: `{items, page, size, total}`.
- **Proximidade** (2.12–2.14): só para usuário logado. Devolve postos ativos até `radiusKm` (padrão 5, máximo 50), do mais próximo ao mais distante, até `limit` resultados (padrão 20, máximo 50). `distanceMeters` é a distância em linha reta (geodésica), arredondada em metros; o trajeto pelas ruas, com instruções, está em `POST /api/v1/navigation/routes` (ver `docs/backend/navigation-guide.md`). **A posição do usuário não é gravada nem registrada em log.**

## 4. Exemplo: cadastro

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

## 5. Modelo de dados (V3)

| Tabela | Papel |
| --- | --- |
| `station_stations` | Cadastro: nome, CNPJ, bandeira, endereço, `location` (geography), horário, status, fechamento temporário, inativação, `version` |
| `station_audit_events` | Auditoria das ações administrativas sobre cada posto |

A V3 cria as extensões `postgis` (se ainda não existir) e `unaccent`.

## 6. Testes

Na pasta `backend` (Docker ativo):

```bash
./mvnw -Dtest='CnpjTest,OpeningHoursTest,StationTest,StationServicesTest' test
./mvnw -Dtest=StationApiIntegrationTest test
```

`StationApiIntegrationTest` usa PostGIS real e cobre: cadastro pelo ADMIN e busca pelo visitante (sem acento), proximidade com distâncias conferidas entre pontos reais de São Luís (124 m e 4,56 km; o posto a 5,7 km fica fora do raio de 5 km), visitante recebendo `401` na proximidade, usuário comum recebendo `403` nas rotas de admin, CNPJ duplicado e inválido, fechamento, reabertura e inativação com auditoria, reuso do CNPJ após inativação, alteração com horário que passa da meia-noite, conflito de versão e validação dos dados.

Checklist de QA:

- Visitante busca por "sao luis" e encontra postos de "São Luís".
- Visitante chamando `/stations/nearby` → `401`; logado → lista ordenada por distância.
- USER chamando qualquer `/api/v1/admin/stations` → `403 ACCESS_DENIED`.
- Dois postos ativos com o mesmo CNPJ → `409`; CNPJ com dígito errado → `400`.
- Posto fechado temporariamente aparece como `TEMPORARILY_CLOSED` com o motivo; após reabrir, volta a `OPEN`/`CLOSED` pelo horário.
- Posto inativado some da busca pública e retorna `404`, mas o ADMIN ainda o vê.

## 7. Fora desta etapa

Preços e disponibilidade de combustíveis, vínculo de gerente, solicitação de cadastro pelo gerente com aprovação, fotos, e avaliação média ficam para as próximas etapas. Rotas por ruas: `docs/backend/navigation-guide.md`.
