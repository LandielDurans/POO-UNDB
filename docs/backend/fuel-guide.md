# FuelFinder — Guia do módulo Fuel (combustíveis e preços)

> **Status:** desenvolvimento · **Referência:** branch `feat/station-managers-and-prices` (Etapa 35) · **Atualizado em:** 05/11/2026  
> **Contrato HTTP:** `docs/openapi/fuel-v1.yaml` · **Migração:** `V5__create_fuel_schema.sql`

O módulo guarda os preços e a disponibilidade dos combustíveis de cada posto. O gerente do posto publica os preços na hora, sem aprovação do ADMIN. Preços fora do padrão exigem confirmação. Qualquer pessoa, inclusive visitante, vê o "cardápio" de preços, o histórico e o cálculo de litros.

Como um ADMIN vincula o gerente ao posto está em `docs/backend/station-guide.md` (seção 3).

## 1. Rotas

| Quem | Rota | O quê |
| --- | --- | --- |
| Visitante | `GET /api/v1/stations/{id}/fuels` | Cardápio: preço atual, data, `stale` e disponibilidade de cada combustível |
| Visitante | `GET /api/v1/stations/{id}/fuels/{fuel}/history?days=30` | Preços publicados no período (1 a 365 dias), do mais antigo ao mais recente |
| Visitante | `GET /api/v1/stations/{id}/fuels/{fuel}/estimate?amount=100.00` | Litros aproximados para o valor (2.30) |
| Gerente | `GET /api/v1/manager/station/fuels` | Cardápio do próprio posto |
| Gerente | `PUT /api/v1/manager/station/fuels/{fuel}/price` | Publica um preço |
| Gerente | `POST` / `DELETE /api/v1/manager/station/fuels/{fuel}/unavailability` | Marca indisponível / reativa |
| Gerente | `GET /api/v1/manager/station/fuels/audit?page=&size=` | Auditoria dos combustíveis do posto (2.55) |

`{fuel}`: `REGULAR_GASOLINE` (gasolina comum), `PREMIUM_GASOLINE` (aditivada), `DIESEL`, `DIESEL_S10` e `ETHANOL` (2.17).

As rotas do gerente exigem o papel `STATION_MANAGER`, e o posto **nunca vem na URL**: é sempre o do vínculo ativo de quem chama. Um gerente não consegue alcançar outra unidade. Posto inexistente ou inativo nas rotas públicas dá `404 STATION_NOT_FOUND`.

## 2. Preços (2.19, 2.20)

```http
PUT /api/v1/manager/station/fuels/REGULAR_GASOLINE/price
Authorization: Bearer <token do gerente>
Content-Type: application/json

{ "price": 5.899, "justification": "PENDING_OPERATIONAL_UPDATE" }
```

- Preço em R$ por litro, maior que zero, até 99,999 e com até **3 casas** (como nas bombas: 5,899).
- O primeiro preço de um combustível passa a oferecê-lo no posto.
- Publicar de novo o mesmo preço confirma que ele continua valendo: gera linha no histórico e zera o "desatualizado".
- `justification` é opcional: `MAINTENANCE`, `TEMPORARY_SHORTAGE`, `TEMPORARY_CLOSURE`, `PENDING_OPERATIONAL_UPDATE` e `OTHER` (2.25). `OTHER` exige `justificationNote`.
- Cada publicação grava em `fuel_price_history` o combustível, o preço anterior e o novo, o responsável, a data, a justificativa e a referência de plausibilidade usada.
- Duas alterações a partir da mesma leitura: a segunda recebe `409 PRICE_MODIFIED`.

Resposta `200`: o combustível atualizado e o resultado da plausibilidade (`plausibility`, nulo quando não havia referência).

## 3. Plausibilidade (2.23)

O preço é comparado com uma referência. Desvio acima de **35%** para cima ou para baixo é "fora do padrão". A conta é exata: 35,00% passa e 35,01% não passa.

**Referências**, na ordem (a primeira disponível vale):

1. **Média do próprio posto** nos últimos 7 dias (`STATION_HISTORY`): os preços publicados no período mais o que estava em vigor no início dele.
2. **Média da cidade** (`CITY_AVERAGE`): preços atuais dos outros postos ativos da mesma cidade e UF, atualizados nos últimos 7 dias. O nome da cidade é comparado sem acentos nem maiúsculas.
3. **Sem referência:** o preço é publicado sem conferência, e o histórico fica sem referência.

A especificação pede a média da ANP como referência. A importação da ANP é prioridade 2, então a média da cidade cumpre esse papel por enquanto. Quando a importação existir, a ANP entra como mais uma estratégia (`PriceReference`), sem mudar a política nem as rotas.

**Fluxo de confirmação:**

1. Preço fora do padrão sem confirmação: `422 PRICE_OUT_OF_RANGE`. **Nada é publicado.** A ocorrência fica na auditoria (`OUTLIER_FLAGGED`).

   ```json
   { "code": "PRICE_OUT_OF_RANGE", "reference": 5.899, "referenceSource": "STATION_HISTORY",
     "deviationPercent": 69.35, "maxDeviationPercent": 35.00, "...": "..." }
   ```

2. O cliente mostra o aviso e, se o gerente confirmar, envia de novo com `"confirmOutlier": true`.
3. O preço é publicado e auditado como `OUTLIER_CONFIRMED`; no histórico fica `outlier_confirmed = true`.

Parâmetros em `application.properties`: `app.fuel.plausibility.window=P7D` e `app.fuel.plausibility.max-deviation=0.35`.

## 4. Disponibilidade (2.18)

```http
POST /api/v1/manager/station/fuels/DIESEL/unavailability
{ "reason": "TEMPORARY_SHORTAGE", "note": "Caminhão atrasado" }
```

- A disponibilidade é independente do preço: indisponível, o combustível continua no cardápio com o último preço e o histórico. O preço pode até ser atualizado.
- O motivo é obrigatório (mesma lista das justificativas; `OTHER` exige `note`).
- A reativação é manual: `DELETE` na mesma rota.
- As duas operações são auditadas (`MARKED_UNAVAILABLE`, `REACTIVATED`).
- Combustível sem preço publicado: `404 FUEL_NOT_OFFERED`. Marcar de novo ou reativar o que já está disponível: `409 INVALID_FUEL_STATE`.
- **Para o ranking (Etapa 36):** combustível indisponível não entra como disponível. O cálculo de litros já o recusa.

## 5. Preço desatualizado e cálculo de litros (2.24, 2.30)

- Preço com **15 dias ou mais** sem atualização sai com `"stale": true`. Continua visível e não é penalizado. O parâmetro é `app.fuel.stale-after=P15D`.
- `GET .../estimate?amount=100.00` (R$ 1 a R$ 10.000, até 2 casas) devolve os litros arredondados **para baixo** em 2 casas: R$ 100 com gasolina a R$ 5,80 dá 17,24 L. Também devolve o preço usado e `stalePrice`, com um `warning` quando o preço está desatualizado.
- Combustível indisponível: `409 FUEL_UNAVAILABLE`.

## 6. Erros

| Status | `code` | Quando |
| --- | --- | --- |
| 400 | (sem code) | Preço, valor, período ou justificativa inválidos; combustível desconhecido na URL |
| 401 | `UNAUTHENTICATED` | Rotas do gerente sem token |
| 403 | `ACCESS_DENIED` / `NOT_A_STATION_MANAGER` | Sem o papel de gerente / papel sem vínculo ativo |
| 404 | `STATION_NOT_FOUND` | Posto inexistente ou inativo |
| 404 | `FUEL_NOT_OFFERED` | Combustível sem preço publicado no posto |
| 409 | `FUEL_UNAVAILABLE` | Cálculo de litros com combustível indisponível |
| 409 | `INVALID_FUEL_STATE` | Marcar indisponível duas vezes ou reativar o que já está disponível |
| 409 | `PRICE_MODIFIED` | Alteração concorrente |
| 422 | `PRICE_OUT_OF_RANGE` | Fora da faixa de 35%, sem confirmação |

## 7. Modelo de dados (V5)

| Tabela | Papel |
| --- | --- |
| `fuel_station_fuels` | Um combustível oferecido por um posto: preço atual, data, disponibilidade e `version` |
| `fuel_price_history` | Cada preço publicado: anterior, novo, responsável, data, justificativa, confirmação de preço fora do padrão e referência usada |
| `fuel_audit_events` | Preços fora do padrão (recusados e confirmados) e mudanças de disponibilidade |

Nada é apagado. CHECKs no banco espelham as regras: motivo obrigatório na indisponibilidade, `OTHER` com descrição, e preço confirmado fora do padrão sempre com a referência.

## 8. Testes

Na pasta `backend` (Docker ativo):

```bash
./mvnw -Dtest='FuelDomainTest,PlausibilityPolicyTest,StationFuelServicesTest' test
./mvnw -Dtest=FuelApiIntegrationTest test
```

`FuelApiIntegrationTest` usa PostgreSQL/PostGIS real e um gerente vinculado pela API. Cobre:

- primeiro preço sem referência, segundo com a média do posto, e o cardápio e o histórico públicos;
- preço 69% acima recusado com `422`, nada publicado, depois confirmado, com a auditoria das duas ocorrências;
- média da cidade sem acento nem maiúsculas; Imperatriz fica fora; preço do vizinho com mais de 7 dias não conta;
- indisponível, cardápio mantendo o preço, cálculo recusado, reativação e auditoria;
- preço de 15 dias marcado como desatualizado, cálculo com aviso, e o mesmo preço publicado de novo zerando o aviso;
- `401` e `403` nas rotas do gerente, validação, e posto inativo sumindo das consultas.

Checklist de QA:

- Gerente publica a gasolina a 5,99 → o visitante vê no cardápio.
- Publicar 9,99 → `422` com a referência; com `confirmOutlier` → `200`, e `/manager/station/fuels/audit` mostra as duas ocorrências.
- Marcar o diesel indisponível → o cardápio mostra o motivo, e o cálculo de litros no diesel dá `409`.
- `estimate?amount=100` na gasolina a 5,80 → 17,24 L.

## 9. Fora desta etapa

Importação da ANP e a área analítica com média da ANP e comparativo geral (2.21, 2.22; prioridade 2), sugestões de preço pelos usuários (2.26–2.28) e notificações (2.29).
