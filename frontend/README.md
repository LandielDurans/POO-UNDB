# FuelFinder — Front-end

Next.js 14 (App Router) + TypeScript + Tailwind CSS.

## Rodar

```bash
cd frontend
npm install
npm run dev
```

Abre em http://localhost:3000. O backend precisa estar em http://localhost:8080
(ou defina `BACKEND_URL`, veja `.env.example`).

## Telas

| Rota | O que faz | Endpoint |
| --- | --- | --- |
| `/` | Página inicial | — |
| `/cadastro` | Cria conta local | `POST /api/v1/auth/register` |
| `/verificar-email?token=...` | Ativa a conta pelo link do e-mail | `POST /api/v1/auth/verify-email` |
| `/login` | Entra na conta | `POST /api/v1/auth/login` |
| `/conta` | Mostra os dados e permite sair | `GET /api/v1/users/me`, `POST /api/v1/auth/logout`, `POST /api/v1/auth/logout-all` |
| `/postos?q=...` | Busca postos por nome, rua ou cidade | `GET /api/v1/stations` |
| `/postos/{id}` | Detalhe do posto, com link pro Waze e Google Maps | `GET /api/v1/stations/{id}` |

Pra testar tudo junto (banco, backend, Mailpit e front), na raiz do projeto:

```bash
docker compose up
```

Os e-mails de verificação aparecem no Mailpit.

## Estrutura

```text
src/
├── app/            # Rotas (cada pasta = uma URL)
├── components/     # Componentes reutilizáveis (ui/ = botão, campo, alerta)
├── lib/            # Chamadas à API e validações
└── types/          # Tipos espelhados do contrato OpenAPI
```

Guia de estudo das decisões: `docs/frontend/guia-de-estudo.md`.
