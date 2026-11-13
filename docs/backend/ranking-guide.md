# FuelFinder — Guia do módulo Ranking

> **Status:** desenvolvimento · **Referência:** branch `feat/station-ranking` (Etapa 36) · **Atualizado em:** 12/11/2026  
> **Contrato HTTP:** `docs/openapi/ranking-v1.yaml`

O ranking compara os postos ativos ao redor do usuário de três formas (2.31): **mais barato**, **mais próximo** e **melhor custo-benefício**. É a vitrine de POO do projeto (2.64): cada forma é uma estratégia polimórfica que implementa a mesma interface.

## 1. Rota

```http
GET /api/v1/rankings?latitude=-2.53&longitude=-44.30&radiusKm=5&limit=20&criterion=BEST_VALUE&fuel=REGULAR_GASOLINE
Authorization: Bearer <access token>
```

| Parâmetro | Padrão | Regra |
| --- | --- | --- |
| `latitude`, `longitude` | — | Obrigatórios. Usados só nesta consulta, nunca gravados (2.14) |
| `radiusKm` | 5 | Até 50 |
| `limit` | 20 | De 1 a 50 |
| `criterion` | `BEST_VALUE` | `CHEAPEST`, `NEAREST` ou `BEST_VALUE` |
| `fuel` | todos | Opcional (2.32): `REGULAR_GASOLINE`, `PREMIUM_GASOLINE`, `DIESEL`, `DIESEL_S10`, `ETHANOL` |

- Exige login, como a busca por proximidade (2.13).
- A resposta não devolve a posição enviada e vem com `Cache-Control: no-store`.
- Parâmetro inválido: `400`.

**Resposta:** `criterion`, `fuel` e `items`, já na ordem, com o melhor primeiro. Cada item tem:

- `position`;
- `station`: id, nome, bandeira, endereço, localização e `operatingStatus`;
- `distanceMeters`: em linha reta;
- `priceInfo`: `COMPLETE`, `PARTIAL` ou `MISSING`;
- `price`: o preço do combustível escolhido;
- `relativePrice`: sem filtro, 0,97 quer dizer 3% abaixo da média da região;
- `prices`: todos os combustíveis do posto, com `stale` e `available`;
- `averageRating`: nulo até a Etapa 37;
- `score`: só no custo-benefício.

## 2. Regras comuns

A ordem de cada estratégia vale dentro de três grupos, nesta ordem:

1. Postos com informação de preço.
2. Postos **sem preço** (`MISSING`), que perdem prioridade (2.32). No "mais próximo", a falta de preço não rebaixa: lá o critério é a distância.
3. Postos **fechados temporariamente** (2.42). Estão indisponíveis para atendimento e não devem ser recomendados.

Outras regras:

- **Combustível indisponível** conta como sem preço (2.18).
- **Preço desatualizado** (15 dias) não é penalizado (2.33). Aparece só como `stale` em `prices`.
- **Sem filtro de combustível** (2.32), preços de combustíveis diferentes são comparados pela razão com a média da região de cada um.
  - O índice do posto é a média dessas razões.
  - A **cobertura** é a fração dos combustíveis vendidos na região que o posto informa. Abaixo de 1, o `priceInfo` sai `PARTIAL`.

## 3. Estratégias

| Critério | Ordem | Empate |
| --- | --- | --- |
| `CHEAPEST` | Menor preço (ou índice) | Mais próximo |
| `NEAREST` | Menor distância | Mais barato |
| `BEST_VALUE` | Maior nota | Mais barato, depois mais próximo |

**Custo-benefício** (2.31): considera só preço, distância e avaliação média, nessa prioridade. Os pesos são fixos, e o usuário não os altera.

```
nota = 100 × (0,5 × preço + 0,3 × distância + 0,2 × avaliação) × (0,7 + 0,3 × cobertura)
```

- **Preço e distância** vão de 0 (pior entre os candidatos) a 1 (melhor). A comparação é só entre os postos com preço e abertos.
- **Avaliação:** de 0 (nota 1) a 1 (nota 5). Sem avaliações, vale 0,5 (neutra). Até a Etapa 37, todos os postos usam a neutra.
- **Cobertura:** reduz em até 30% a nota de quem não informa todos os combustíveis comparados. Evita recomendar como melhor um posto com informação insuficiente (2.32, 2.33).

Exemplo (gasolina): A a 1 km por R$ 6,00, B a 3 km por R$ 5,50.

- B fica com 100 × (0,5 × 1 + 0,3 × 0 + 0,2 × 0,5) = 60.
- A fica com 100 × (0 + 0,3 × 1 + 0,1) = 40.

O preço pesa mais que a distância, então B vence.

## 4. Organização (POO e hexagonal)

| Camada | Classe | Papel |
| --- | --- | --- |
| Domínio | `RankingStrategy` | Interface: `criterion()`, `order(context)`, `score(...)` e `demotesMissingPrices()` |
| Domínio | `CheapestStrategy`, `NearestStrategy`, `BestValueStrategy` | As três formas de ordenar, sem herança entre si |
| Domínio | `RankingContext` | Índices de preço, cobertura e limites para normalizar |
| Domínio | `StationRanker` | Aplica as regras comuns e a estratégia escolhida |
| Aplicação | `RankingService` | Junta postos próximos, preços e avaliações |
| Adapters | `RankingStationsAdapter`, `RankingPricesAdapter`, `NoStationRatings` | Pontes para os módulos `station` e `fuel`, e a média de avaliações, que fica vazia até a Etapa 37 |

Nova estratégia: implementar `RankingStrategy`, criar o valor em `RankingCriterion` e registrar na `RankingConfiguration`. O `StationRanker` recusa subir sem uma estratégia para cada critério.

## 5. Testes

```bash
./mvnw -Dtest='StationRankerTest,RankingApiIntegrationTest' test
```

**`StationRankerTest`**, com as notas conferidas à mão:

- mais barato com sem-preço e fechado no fim;
- mais próximo sem rebaixar quem não tem preço;
- custo-benefício: preço acima da distância (60 × 40), avaliação como último critério (100, 90 e 80) e penalidade por cobertura (76,5);
- índice contra a média da região.

**`RankingApiIntegrationTest`**, com PostGIS real:

- as três estratégias;
- posto fora do raio excluído;
- combustível indisponível como `MISSING`;
- preço de 30 dias sem penalidade;
- posto fechado temporariamente no fim;
- `401` e validação dos parâmetros.
