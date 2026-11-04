# FuelFinder — Guia do módulo Navigation (rotas)

> **Status:** desenvolvimento · **Referência:** branch `feat/navigation-graphhopper` (Etapa 34) · **Atualizado em:** 04/11/2026  
> **Contrato HTTP:** `docs/openapi/navigation-v1.yaml` · **Motor de rotas:** GraphHopper auto-hospedado em Docker

O módulo calcula a rota de carro da posição do usuário até um posto: distância, tempo estimado, instruções curva a curva em português e o traçado para desenhar no mapa. O GraphHopper roda em um container da própria stack; não há chamada a serviço externo, chave de API nem limite de requisições de terceiros.

## 1. Rota

| Método | Rota | Quem | Respostas |
| --- | --- | --- | --- |
| `POST` | `/api/v1/navigation/routes` | Usuário logado | `200`, `400`, `401`, `404`, `422`, `503`, `504` |

```http
POST /api/v1/navigation/routes
Authorization: Bearer <access token>
Content-Type: application/json

{ "stationId": "<id do posto>", "origin": { "latitude": -2.5307, "longitude": -44.3068 } }
```

Resposta `200` (resumida), com `Cache-Control: no-store`:

```json
{
  "station": { "id": "…", "name": "Posto Litorâneo", "address": { "street": "…", "city": "São Luís", "state": "MA" },
               "location": { "latitude": -2.4945, "longitude": -44.247 }, "operatingStatus": "OPEN" },
  "distanceMeters": 10805,
  "durationSeconds": 802,
  "bbox": [-44.30786, -2.530711, -44.247303, -2.494453],
  "geometry": { "type": "LineString", "coordinates": [[-44.306949, -2.530711], "…", [-44.247303, -2.494453]] },
  "instructions": [
    { "text": "Continue na Avenida Senador Vitorino Freire", "streetName": "Avenida Senador Vitorino Freire",
      "maneuver": "CONTINUE", "distanceMeters": 2344, "durationSeconds": 154, "pointRange": [0, 69], "exitNumber": null },
    { "text": "Na rotatória, saia na 3 saida em direção a Avenida Santo Antônio", "maneuver": "ENTER_ROUNDABOUT",
      "exitNumber": 3, "…": "…" },
    { "text": "Destino alcançado!", "streetName": "", "maneuver": "ARRIVE", "distanceMeters": 0, "durationSeconds": 0,
      "pointRange": [255, 255], "exitNumber": null }
  ],
  "externalLinks": { "googleMaps": "https://www.google.com/maps/dir/?api=1&destination=-2.494500%2C-44.247000&travelmode=driving&dir_action=navigate",
                     "waze": "https://waze.com/ul?ll=-2.494500%2C-44.247000&navigate=yes" },
  "attribution": { "copyrights": ["GraphHopper", "OpenStreetMap contributors"], "url": "https://www.openstreetmap.org/copyright" },
  "mapDataTimestamp": "2026-11-03T00:32:34Z",
  "calculatedAt": "2026-11-04T12:00:00Z"
}
```

Os valores acima são de uma rota real (Praça Deodoro → Av. Litorânea, pela Ponte Bandeira Tribuzi), calculada em 75 ms.

**Campos:**

- `geometry` e `bbox` seguem o GeoJSON: **`[longitude, latitude]`**. O traçado começa no ponto da rua mais próximo da origem, não na posição exata enviada.
- `pointRange` aponta para índices de `geometry.coordinates`: o trecho daquela instrução.
- `maneuver`: `CONTINUE`, `TURN_SLIGHT_LEFT`, `TURN_LEFT`, `TURN_SHARP_LEFT`, `TURN_SLIGHT_RIGHT`, `TURN_RIGHT`, `TURN_SHARP_RIGHT`, `KEEP_LEFT`, `KEEP_RIGHT`, `U_TURN`, `U_TURN_LEFT`, `U_TURN_RIGHT`, `ENTER_ROUNDABOUT` (com `exitNumber`, que vem `null` se a rota termina dentro da rotatória, antes de qualquer saída), `LEAVE_ROUNDABOUT`, `FERRY`, `VIA_REACHED`, `ARRIVE` e `UNKNOWN`. São nomes do FuelFinder, independentes das constantes do GraphHopper.
- `operatingStatus` do posto vem junto: posto fechado também recebe rota, e a tela pode avisar.

## 2. Erros

Todos em `application/problem+json`, com `code` estável e texto fixo; **nada da requisição volta na resposta** (nem a posição).

| Status | `code` | Quando | `externalLinks` |
| --- | --- | --- | --- |
| 400 | (sem code) | Corpo inválido, coordenada fora de ±90/±180, `stationId` que não é UUID | não |
| 401 | `UNAUTHENTICATED` | Sem token ou token inválido | não |
| 404 | `STATION_NOT_FOUND` | Posto inexistente ou inativo | não |
| 422 | `ORIGIN_NOT_ROUTABLE` | Posição fora do mapa carregado ou longe de qualquer rua | sim |
| 422 | `DESTINATION_NOT_ROUTABLE` | Posto fora do mapa carregado ou longe de rua | sim |
| 422 | `ROUTE_NOT_FOUND` | Não há caminho de carro entre os dois pontos | sim |
| 503 | `ROUTING_UNAVAILABLE` | GraphHopper fora do ar, ainda importando o mapa ou sobrecarregado; vem com `Retry-After: 30` | sim |
| 504 | `ROUTING_TIMEOUT` | GraphHopper não respondeu em 5 s | sim |

Quando a rota falha, `externalLinks` permite abrir o destino no Google Maps ou no Waze (especificação 2.49).

## 3. Recálculo e papel do backend (2.47, 2.48)

- **Sem estado:** cada chamada é um cálculo completo. Para recalcular, o cliente chama de novo com a posição atual.
- **O cliente acompanha o GPS.** Sugestão para o front: recalcular quando o usuário se afastar mais de ~50 m do traçado por duas leituras seguidas, ou quando pedir, com intervalo mínimo de ~10 s; em `503`/`504`, manter a última rota na tela, oferecer `externalLinks` e respeitar o `Retry-After`.
- **Por que a rota passa pelo backend:** o GraphHopper não tem autenticação e versões antigas tiveram falha grave de execução remota de código (GHSA-mg8w-mq9r-f9c6). Por isso ele fica só na rede interna, e o backend exige login (especificação 2.13), escolhe o destino pelo cadastro de postos e envia ao GraphHopper apenas uma lista fechada de campos (nunca `custom_model`).
- **Limite de carga:** no máximo 8 cálculos simultâneos (`GRAPHHOPPER_MAX_CONCURRENT_REQUESTS`); acima disso a resposta é `503` imediato, em vez de enfileirar e derrubar o GraphHopper. Consultas que passem de 10 s são cortadas pelo próprio GraphHopper.
- **Fora do escopo:** direção do veículo (heading), rotas alternativas, trânsito em tempo real e a tela de navegação (front).

## 4. Privacidade (2.14, 2.48)

- A posição só trafega no **corpo** do POST: não aparece em URL, histórico do navegador nem log de proxy.
- Nada é gravado: o módulo não tem tabela, migração nem cache. O controller nem lê quem é o usuário, então nenhuma posição fica associada a alguém.
- O backend não registra corpo nem mensagens do GraphHopper (que trazem coordenadas); os logs levam só o tipo da falha. `toString()` dos objetos com posição é mascarado, inclusive o da resposta (o traçado começa perto da origem).
- Os dois loggers do Spring que copiariam para o log a mensagem de erro de um JSON malformado (`HandlerMethod` e `ExceptionHandlerExceptionResolver`) ficam fixos em `INFO` no `application.properties`, mesmo com `debug` ou `trace` ligados. Não os rebaixe.
- No GraphHopper: só `POST /route` (o `GET` registraria os pontos), log de requisições desligado, os loggers que escreveriam coordenadas em `WARN` e logs só no console. A porta `8989` só é publicada em `127.0.0.1`; a de admin (`8990`, com `/metrics` e `/threads`) nunca.
- Os links externos levam só a posição do **posto**.
- Um teste de integração faz rotas reais e envia origens em formato errado, com os logs do Spring Web e do módulo em `TRACE`, e confere que **nenhuma** coordenada de origem aparece nos logs do backend nem nos do container do GraphHopper.

## 5. Rodando o GraphHopper

O serviço `graphhopper` está no `docker-compose.yml` da raiz. Imagem: comunidade `israelhikingmap/graphhopper:12.0-pre3`, **fixada por digest** (`sha256:e5bfc3e2…0ab3`). É a única tag corrigida para a GHSA-mg8w-mq9r-f9c6 com pelo menos duas semanas; a 11.0 e anteriores são vulneráveis.

Primeira subida (na raiz do repositório):

```bash
docker compose up -d graphhopper
docker compose logs -f graphhopper     # esperar "loaded graph at:" e depois "Started oejs.Server"
docker compose ps graphhopper          # (healthy)
curl -s http://localhost:8989/info     # versão 12.0, bbox do Maranhão, data do mapa
```

O que acontece (`backend/infra/graphhopper/start.sh`):

1. Baixa o mapa do Maranhão (openstreetmap.fr, ~41 MB) **só na primeira vez**, para o volume `fuelfinder_graphhopper_data`.
2. Importa e prepara o grafo de carro com restrições de conversão (`turn_costs`) e CH.
3. Nas subidas seguintes, carrega o grafo pronto do volume.

Medições no dia 0 (notebook de desenvolvimento):

| Medida | Valor |
| --- | --- |
| Primeira importação | ~2 min (preparação CH: 117 s) |
| Heap usado na importação | 723 MB de 1 GB |
| Memória do container | 1,03 GiB (limite 1,5 GiB) |
| Grafo em disco | 88 MB |
| Reinício com grafo pronto | 3 s |
| Rota de 10,8 km em São Luís | 75 ms |

Durante a importação o backend continua funcionando (login, postos); só a rota responde `503 ROUTING_UNAVAILABLE`.

**Configuração:** `backend/infra/graphhopper/config.yml`, derivado do `config-example.yml` 12.0-pre3 (Apache-2.0): só carro, sem elevação (não baixa SRTM), vias de pedestre/bicicleta ignoradas e as regras de privacidade acima. Ao mudar esse arquivo, a pasta do grafo muda junto (ela leva o hash do arquivo) e a próxima subida reimporta sozinha.

**Variáveis** (todas opcionais; ver `.env.example`):

| Variável | Padrão | Uso |
| --- | --- | --- |
| `GRAPHHOPPER_URL` | `http://localhost:8989` (no compose: `http://graphhopper:8989`) | Endereço que o backend usa |
| `GRAPHHOPPER_OSM_URL` | Maranhão no openstreetmap.fr | Mapa baixado na primeira subida |
| `GRAPHHOPPER_OSM_MD5_URL` | vazio | Confere o download (ex.: `…/maranhao.osm.pbf.md5`) |
| `GRAPHHOPPER_JAVA_OPTS` | `-Xmx1g -Xms1g` | Memória do GraphHopper |
| `GRAPHHOPPER_MEM_LIMIT` | `1536m` | Limite do container |
| `GRAPHHOPPER_PORT` | `8989` | Porta publicada em 127.0.0.1 |
| `GRAPHHOPPER_CONNECT_TIMEOUT` / `GRAPHHOPPER_READ_TIMEOUT` | `PT2S` / `PT5S` | Tempos de espera do backend |
| `GRAPHHOPPER_MAX_CONCURRENT_REQUESTS` | `8` | Cálculos simultâneos |

**Mapa maior (Nordeste, ~424 MB):** use um snapshot datado da Geofabrik (reproduzível), por exemplo `GRAPHHOPPER_OSM_URL=https://download.geofabrik.de/south-america/brazil/nordeste-261101.osm.pbf`, com `GRAPHHOPPER_JAVA_OPTS=-Xmx2g -Xms2g` e `GRAPHHOPPER_MEM_LIMIT=3g` (estimativa; medir). Se usar `GRAPHHOPPER_OSM_MD5_URL`, troque junto (a Geofabrik publica `<arquivo>.md5`) ou deixe vazio. O MD5 é baixado antes do mapa; se ele falhar, o mapa nem é baixado.

**Liberar memória:** `docker compose stop graphhopper` (o resto da stack continua; rotas respondem 503).

**Recomeçar do zero só o GraphHopper:** `docker compose rm -sf graphhopper && docker volume rm fuelfinder_graphhopper_data && docker compose up -d graphhopper`. **Nunca** use `docker compose down -v`: apagaria também o banco.

**Rodando o backend fora do Docker** (`./mvnw spring-boot:run`): o padrão `http://localhost:8989` já alcança o GraphHopper publicado.

**Plano B**, se a imagem comunitária deixar de servir: `backend/infra/graphhopper/Dockerfile` próprio sobre `eclipse-temurin:21-jre`, com o `graphhopper-web-11.1.jar` oficial do Maven Central (SHA-256 `8462f758d9ea49edaded557cec5c687a0a24f004ec371cd4daaeb0534824ea33`), rodando sem root e com a config 11.1. O código Java não muda (mesma API `POST /route`).

## 6. Licenças e créditos

- GraphHopper: Apache-2.0 (uso auto-hospedado sem restrição). Imagem comunitária: MIT.
- Dados do mapa: OpenStreetMap, licença **ODbL**. A tela que mostrar a rota deve exibir o crédito "© OpenStreetMap contributors" com link para `https://www.openstreetmap.org/copyright`; a resposta já traz `attribution` com o texto e o link.
- Arquivos de mapa (`*.osm.pbf`) nunca vão para o Git (repo público). O teste usa um mapa **sintético** (`backend/src/test/resources/graphhopper/sao-luis-fixture.osm`), com ruas inventadas.

## 7. Testes

Na pasta `backend` (Docker ativo):

```bash
./mvnw -Dtest='NavigationDomainTest,NavigationApplicationTest,GraphHopperRoutingAdapterTest,GraphHopperRoutingAdapterNetworkTest,GraphHopperConfigFileTest,NavigationControllerTest' test
./mvnw -Dtest=NavigationApiIntegrationTest test
```

`NavigationApiIntegrationTest` sobe PostGIS e o **mesmo** GraphHopper do compose (mesmo digest e mesmo `config.yml`) com o mapa sintético, que fica pronto em ~2 s. Cobre: rota com "Vire à esquerda na Rua Fixture Meio" e "Destino alcançado!", recálculo de uma posição mais próxima, posto fechado temporariamente, `401` sem login, `404` para posto inexistente e inativo, `422` para origem e posto fora do mapa (com links) e a privacidade nos logs dos dois lados, com o Spring Web em `TRACE` e origens malformadas. Os demais testes cobrem mapeamento de manobras (inclusive rota que termina dentro da rotatória) e erros (pelo nome completo da classe em `hints[].details`), `toString()` mascarado, corpo exato enviado ao GraphHopper, limite de chamadas simultâneas, tempo esgotado, servidor fora do ar e URL do GraphHopper inválida com o cliente HTTP real, as regras do `config.yml` e a camada web.

Checklist de QA:

- Sem token → `401`; com token e posto válido em São Luís → `200` com instruções em português.
- `docker compose stop graphhopper` → `503 ROUTING_UNAVAILABLE` com `Retry-After` e links; `start` → volta a `200`.
- Origem em outra região (ex.: São Paulo) → `422 ORIGIN_NOT_ROUTABLE` com links.
- `docker compose logs graphhopper backend | grep <coordenada usada>` → nada.
