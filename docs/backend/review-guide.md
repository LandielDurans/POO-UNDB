# FuelFinder — Guia dos módulos Review e Favorite (avaliações e favoritos)

> **Status:** desenvolvimento · **Referência:** branch `feat/reviews-and-favorites` (Etapa 37) · **Atualizado em:** 12/11/2026  
> **Contratos HTTP:** `docs/openapi/review-v1.yaml` · **Migrações:** `V6__create_review_schema.sql`, `V7__create_favorite_schema.sql`

## 1. Rotas

| Quem | Rota | O quê |
| --- | --- | --- |
| Visitante | `GET /api/v1/stations/{id}/reviews?page=&size=` | Avaliações ativas, da mais recente para a mais antiga |
| Visitante | `GET /api/v1/stations/{id}/reviews/summary` | Média geral e média por critério, e a quantidade |
| Usuário logado | `POST /api/v1/stations/{id}/reviews` | Avalia o posto |
| Autor | `PUT /api/v1/reviews/{reviewId}` | Edita a própria avaliação, por até 3 minutos |
| Autor | `DELETE /api/v1/reviews/{reviewId}` | Exclui a própria avaliação, a qualquer momento |
| ADMIN | `POST /api/v1/admin/reviews/{reviewId}/removal` | Remove um conteúdo inadequado (auditado) |
| Usuário logado | `GET /api/v1/me/favorites` | Meus postos favoritos |
| Usuário logado | `PUT` / `DELETE /api/v1/me/favorites/{stationId}` | Adiciona / remove dos favoritos |

## 2. Avaliações (2.34 a 2.38)

```http
POST /api/v1/stations/{id}/reviews
Authorization: Bearer <access token>
Content-Type: application/json

{ "service": 5, "cleanliness": 4, "fuelQuality": 5, "price": 3, "comment": "Atendimento rápido" }
```

- **Quatro notas de 1 a 5:** atendimento (`service`), estrutura e limpeza (`cleanliness`), qualidade do combustível (`fuelQuality`) e preço (`price`). O comentário é opcional, com até 500 caracteres.
- **Nota geral** (`overall`): a média das quatro, calculada pelo backend com 2 casas. Não é enviada. No exemplo, 4,25.
- **Publicação imediata**, sem aprovação. A moderação é posterior.
- **Intervalo mínimo:** o mesmo usuário só avalia o mesmo posto de novo **7 dias** depois da avaliação anterior. Antes disso, `409 REVIEW_TOO_SOON` com `nextAllowedAt`.
  - Excluir a avaliação não reabre o intervalo, para não virar atalho.
  - Uma trava por autor e posto no banco impede que duas publicações simultâneas furem a regra.
- **Edição:** só o autor, e só nos **3 minutos** seguintes à publicação. Depois disso, `409 REVIEW_EDIT_WINDOW_CLOSED`.
- **Exclusão:** só o autor, a qualquer momento. A avaliação sai da listagem e das médias, mas fica no banco com status `DELETED`.
- **Avaliação de outra pessoa:** editar ou excluir dá `403 REVIEW_NOT_OWNED`.
- **Moderação (2.38):** o ADMIN remove uma avaliação com um motivo.
  - Motivos: `OFFENSIVE`, `SPAM`, `FALSE_INFORMATION`, `IRRELEVANT` e `OTHER` (exige `note`).
  - A remoção grava `review_moderation_events`, com quem, quando e por quê.
- **Privacidade:** a resposta não expõe quem escreveu. `mine` indica as avaliações do próprio usuário logado, e `editableUntil` diz até quando ele ainda pode editar.
- **Médias:** contam só as avaliações ativas. `summary` traz a média geral (`averageRating`) e a média de cada critério.
- **No ranking:** a média geral alimenta o custo-benefício. Posto sem avaliações usa a nota neutra.

Fora desta etapa: denúncias de avaliações pelos usuários (2.39).

## 3. Favoritos (2.40)

- `PUT` e `DELETE` são idempotentes e respondem `204`.
- Posto inexistente ou inativo no `PUT`: `404 STATION_NOT_FOUND`.
- A lista vai do favorito mais recente ao mais antigo. Cada item tem os dados do posto e o `operatingStatus` do momento.
- Postos inativados saem da lista.
- Cada usuário vê só a própria lista.
- Histórico de postos visualizados não faz parte do MVP.

## 4. Erros

| Status | `code` | Quando |
| --- | --- | --- |
| 400 | (sem code) | Nota fora de 1 a 5, nota faltando, comentário longo, motivo `OTHER` sem `note` |
| 401 | `UNAUTHENTICATED` | Publicar, editar, excluir ou usar favoritos sem login |
| 403 | `REVIEW_NOT_OWNED` / `ACCESS_DENIED` | Avaliação de outra pessoa / remoção sem ser ADMIN |
| 404 | `STATION_NOT_FOUND` / `REVIEW_NOT_FOUND` | Posto inexistente ou inativo / avaliação inexistente |
| 409 | `REVIEW_TOO_SOON` | Mesmo posto antes de 7 dias (com `nextAllowedAt`) |
| 409 | `REVIEW_EDIT_WINDOW_CLOSED` | Edição depois de 3 minutos |
| 409 | `INVALID_REVIEW_STATE` | Avaliação já excluída ou removida |
| 409 | `REVIEW_MODIFIED` | Alteração concorrente |

## 5. Modelo de dados

| Tabela | Papel |
| --- | --- |
| `review_reviews` (V6) | Avaliações: quatro notas, nota geral, comentário, status (`ACTIVE`, `DELETED`, `REMOVED`), datas e `version` |
| `review_moderation_events` (V6) | Auditoria das remoções pelo ADMIN |
| `favorite_favorites` (V7) | Um par usuário–posto por favorito, com a data |

Parâmetros em `application.properties`: `app.review.min-interval=P7D` e `app.review.edit-window=PT3M`.

## 6. Testes

```bash
./mvnw -Dtest='ReviewTest,ReviewServiceTest,ReviewAndFavoriteApiIntegrationTest' test
```

`ReviewAndFavoriteApiIntegrationTest` (PostGIS real) cobre:

- publicação e leitura pelo visitante, com as médias calculadas;
- a média chegando ao ranking;
- o intervalo de 7 dias, inclusive depois de excluir;
- a edição pelo autor e o bloqueio de terceiros;
- o prazo de 3 minutos e a exclusão;
- a remoção pelo ADMIN com auditoria;
- a validação das notas;
- os favoritos: idempotência, lista por usuário, posto inativo sumindo e `401`.
