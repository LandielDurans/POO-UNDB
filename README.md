# ⛽ FuelFinder

> Projeto acadêmico desenvolvido no contexto de Projeto Baseado em Problemas (PJBL) da disciplina de Programação Orientada a Objetos (POO), na UNDB.

O **FuelFinder** é uma aplicação web em desenvolvimento que auxilia motoristas a encontrar postos, consultar preços de combustíveis e avaliar opções de abastecimento. A proposta combina informações de localização, preços publicados pelos postos e recursos de navegação para tornar a decisão de abastecimento mais clara.

O projeto também contempla uma área de gestão: administradores cadastram e mantêm os postos, enquanto gerentes vinculados atualizam preços e informam a disponibilidade dos combustíveis.

> **Estado desta versão:** o repositório já contém módulos funcionais de identidade/autenticação, cadastro e consulta de postos, gestão de postos e gerentes, preços e disponibilidade de combustíveis, histórico, estimativa de litros e cálculo de rotas com GraphHopper. A interface Next.js inclui páginas de busca e detalhes de postos, além dos fluxos de conta. Este README descreve o código e os contratos encontrados no repositório enviado; não presume que integrações externas ou funcionalidades ainda não conectadas estejam disponíveis.

---

## 📌 Índice

- [Objetivos](#-objetivos)
- [Visão geral e funcionalidades](#-visão-geral-e-funcionalidades)
- [Tecnologias](#-tecnologias)
- [Arquitetura](#-arquitetura)
- [Conceitos de POO](#-conceitos-de-poo)
- [Estrutura do repositório](#-estrutura-do-repositório)
- [Pré-requisitos](#-pré-requisitos)
- [Configuração e execução local](#-configuração-e-execução-local)
- [API disponível](#-api-disponível)
- [Testes e integração contínua](#-testes-e-integração-contínua)
- [Documentação complementar](#-documentação-complementar)
- [Equipe](#-equipe)
- [Contribuição](#-contribuição)
- [Próximas etapas](#-próximas-etapas)
- [Licença](#-licença)

---

## 🎯 Objetivos

O FuelFinder tem como objetivos:

- facilitar a localização e a consulta de postos de combustíveis;
- apresentar preços e disponibilidade informados pelos estabelecimentos;
- oferecer histórico de preços para apoiar a comparação;
- estimar a quantidade aproximada de litros correspondente a um valor;
- calcular rotas de carro entre a posição do usuário e um posto;
- disponibilizar recursos de gestão para administradores e gerentes;
- aplicar Programação Orientada a Objetos, arquitetura modular e princípios de baixo acoplamento;
- praticar testes automatizados, versionamento, documentação e integração contínua.

A plataforma deve apresentar com clareza a origem e a atualidade das informações. Um preço exibido corresponde ao último valor publicado no sistema, podendo ser sinalizado como desatualizado; não deve ser interpretado automaticamente como confirmação em tempo real na bomba.

## ✨ Visão geral e funcionalidades

### Funcionalidades presentes no código

| Área | Funcionalidade | Situação |
|---|---|---|
| Identidade | Cadastro local de usuário e verificação de e-mail por token | Implementado |
| Autenticação | Login, JWT, renovação de sessão, logout e encerramento de todas as sessões | Implementado no back-end |
| Perfil | Consulta dos dados do usuário autenticado | Implementado no back-end |
| Administração | Provisionamento opcional de conta `SUPER_ADMIN` por variáveis de ambiente | Implementado |
| Postos | Busca pública por nome, endereço ou cidade e consulta de detalhes | Implementado |
| Proximidade | Busca de postos próximos com coordenadas, raio e limite | Implementado no back-end; requer usuário autenticado |
| Gestão de postos | Cadastro, edição, fechamento temporário, reabertura e inativação lógica | Implementado no back-end para ADMIN |
| Gerentes | Vínculo, substituição, consulta e remoção do gerente de um posto | Implementado no back-end para ADMIN |
| Combustíveis | Consulta do cardápio de preços, disponibilidade e data de atualização | Implementado |
| Gestão de preços | Publicação e atualização de preços por gerente vinculado | Implementado no back-end |
| Disponibilidade | Marcação de combustível indisponível e reativação | Implementado no back-end |
| Histórico | Consulta do histórico de preços por combustível | Implementado |
| Estimativa | Cálculo aproximado de litros a partir de um valor em reais | Implementado no back-end |
| Plausibilidade | Comparação do preço publicado com referências disponíveis e confirmação de valores fora da faixa | Implementado |
| Auditoria | Registro de ações administrativas e alterações de combustíveis | Implementado no back-end |
| Navegação | Cálculo de rota de carro, distância, duração, instruções e geometria do trajeto | Implementado no back-end com GraphHopper |
| Interface web | Página inicial, busca e detalhes de postos, cadastro, verificação, login e conta | Implementado no front-end |
| Comparação de custo total | Comparação automatizada entre preço do combustível e custo do deslocamento | Não identificada como fluxo completo no código atual |
| Integração oficial de preços ANP | Importação automática de dados da ANP | Não implementada; a política atual usa histórico do posto e média da cidade como referências |

**Nota sobre a implementação:** algumas operações de gestão, preços, proximidade e navegação estão disponíveis na API, mas não devem ser descritas como telas completas do front-end sem conferir a interface correspondente. A documentação separa deliberadamente recursos do back-end e recursos visíveis na aplicação web.

### Regras relevantes do domínio

- Os combustíveis suportados são `REGULAR_GASOLINE`, `PREMIUM_GASOLINE`, `DIESEL`, `DIESEL_S10` e `ETHANOL`.
- O preço por litro aceita até três casas decimais, para representar valores como `5.899`.
- Um combustível pode permanecer listado mesmo quando estiver temporariamente indisponível; nesse caso, o último preço continua registrado, mas não é tratado como disponível para estimativas.
- Preços podem ser sinalizados quando se afastam mais de 35% da primeira referência disponível. A publicação exige confirmação explícita do gerente.
- Um preço é marcado como desatualizado após 15 dias sem atualização, conforme a configuração atual.
- O histórico público permite consultar períodos de 1 a 365 dias.
- A busca pública não expõe postos inativos. A inativação é lógica: os registros não são apagados.
- O vínculo de gerente é controlado pelo ADMIN; o gerente opera somente o posto associado à sua conta.
- A posição enviada para cálculo de rota é usada na requisição e não deve ser tratada como dado persistido do perfil.

---

## 🧰 Tecnologias

### Back-end

- **Java 21** — linguagem principal.
- **Spring Boot** — base da aplicação e configuração dos módulos.
- **Spring Web MVC** — API REST.
- **Spring Security** — autenticação e proteção dos endpoints.
- **JWT** — emissão e validação de tokens de acesso.
- **Spring Data JPA / Hibernate** — persistência de entidades.
- **JDBC** — operações específicas de persistência.
- **PostgreSQL 17** — banco de dados relacional.
- **PostGIS** — suporte a dados e consultas geoespaciais.
- **Flyway** — versionamento e execução das migrações do banco.
- **Spring Security Crypto** — hash de senhas com PBKDF2.
- **Springdoc OpenAPI** — documentação dos contratos HTTP e Swagger UI.
- **Maven Wrapper** — build reproduzível.
- **JUnit, Mockito, MockMvc e Testcontainers** — suporte aos testes automatizados.

### Front-end

- **Next.js 14 (App Router)** — estrutura da aplicação web.
- **React 18** — construção de interfaces.
- **TypeScript** — tipagem estática.
- **Tailwind CSS** — estilização.
- **Lucide React** — ícones.
- **ESLint** — análise estática.

### Infraestrutura

- **Docker e Docker Compose** — execução dos serviços locais.
- **Mailpit** — captura de e-mails em desenvolvimento.
- **GraphHopper** — motor de cálculo de rotas auto-hospedado.
- **OpenStreetMap** — dados cartográficos utilizados pelo serviço de rotas.
- **GitHub Actions** — integração contínua do back-end.

---

## 🏗️ Arquitetura

O sistema é organizado como um **monólito modular**, com módulos de negócio separados e aplicação de conceitos da **Arquitetura Hexagonal (Ports and Adapters)**. Essa abordagem procura manter regras de domínio e casos de uso independentes dos detalhes de transporte HTTP, banco de dados e serviços de infraestrutura.

### Módulos do back-end

```text
br/com/fuelfinder/
├── identity/
│   ├── domain/          # Usuários, credenciais, papéis e estados
│   ├── application/     # Casos de uso, portas e serviços
│   └── adapter/        # HTTP, persistência, segurança e e-mail
│
├── station/
│   ├── domain/          # Postos, endereço, localização e estados
│   ├── application/     # Cadastro, consulta e gestão de postos
│   └── adapter/        # Controllers e persistência geoespacial
│
├── fuel/
│   ├── domain/          # Combustíveis, preços e disponibilidade
│   ├── application/     # Publicação, consulta, histórico e auditoria
│   └── adapter/        # API HTTP, persistência e integração com postos
│
├── navigation/
│   ├── domain/          # Modelos e regras de navegação
│   ├── application/     # Caso de uso de cálculo de rota
│   └── adapter/        # API HTTP e integração GraphHopper
│
├── shared/              # Componentes compartilhados
└── FuelfinderApplication.java
```

A estrutura exata de subpacotes pode evoluir conforme os módulos amadurecem. O princípio arquitetural central é manter as dependências apontadas para o domínio e para os contratos da aplicação, deixando as tecnologias concretas nas implementações dos adaptadores.

### Responsabilidades

- **`domain`**: concentra entidades, objetos de valor, enumerações, invariantes e regras essenciais do negócio.
- **`application`**: coordena os casos de uso e declara portas de entrada e saída.
- **`adapter/in`**: recebe chamadas externas, como requisições HTTP e tarefas agendadas.
- **`adapter/out`**: implementa integrações externas, como repositórios, banco de dados, e-mail e motor de rotas.
- **`shared`**: reúne configurações e componentes transversais que são realmente compartilhados.

### Integrações e fluxo geral

```text
┌────────────────────┐
│  Front-end Next.js │
└─────────┬──────────┘
          │ HTTP / JSON
          ▼
┌───────────────────────────────┐
│       API Spring Boot         │
│                               │
│  Identity │ Station │ Fuel    │
│           │         │         │
│        Navigation             │
└───────┬───────────┬───────────┘
        │           │
        ▼           ▼
┌──────────────┐  ┌────────────────┐
│ PostgreSQL   │  │ GraphHopper    │
│ + PostGIS    │  │ + OpenStreetMap│
└──────────────┘  └────────────────┘

        API de e-mail
              │
              ▼
           Mailpit
       (desenvolvimento)
```

O diagrama representa os principais componentes e não substitui os diagramas técnicos de cada módulo. Em desenvolvimento, o Mailpit recebe as mensagens SMTP para inspeção local.

---

## 🧠 Conceitos de POO

O código aplica conceitos de orientação a objetos em diferentes contextos do domínio.

| Conceito | Exemplo no projeto | Aplicação |
|---|---|---|
| Encapsulamento | `User`, `StationFuel` e modelos de posto | O estado é protegido e alterado por operações controladas. |
| Abstração | Portas de entrada e saída da aplicação | Os casos de uso dependem de contratos, não de detalhes de infraestrutura. |
| Polimorfismo | Implementações de interfaces de persistência e integração | Diferentes adaptadores podem cumprir o mesmo contrato. |
| Composição | Serviços de aplicação e políticas recebem dependências | O comportamento resulta da colaboração entre objetos. |
| Objetos de valor | `Email`, `UserId`, `PricePerLiter` e `Justification` | Representam valores com validação e semântica próprias. |
| Enumerações | `UserRole`, `UserStatus`, `FuelType` e estados operacionais | Restringem valores a conjuntos conhecidos pelo domínio. |
| Invariantes | Regras de preço, disponibilidade e transições de estado | Impedem que o domínio assuma estados inválidos. |
| Injeção de dependências | Configurações dos módulos Spring | Separa criação e utilização dos componentes. |
| Tratamento de exceções | Exceções específicas de domínio e aplicação | Comunica violações de regras e falhas de casos de uso. |

---

## 📂 Estrutura do repositório

```text
POO-UNDB/
├── .github/
│   ├── workflows/
│   │   └── ci.yml                    # Integração contínua
│   └── PULL_REQUEST_TEMPLATE.md
│
├── backend/
│   ├── infra/
│   │   ├── Dockerfile
│   │   ├── compose.dev.yml            # Stack reduzida do back-end
│   │   └── graphhopper/               # Configuração do motor de rotas
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/br/com/fuelfinder/
│   │   │   │   ├── identity/
│   │   │   │   ├── station/
│   │   │   │   ├── fuel/
│   │   │   │   ├── navigation/
│   │   │   │   ├── shared/
│   │   │   │   └── FuelfinderApplication.java
│   │   │   └── resources/
│   │   │       ├── db/migration/
│   │   │       └── application.properties
│   │   └── test/                      # Testes automatizados
│   ├── mvnw
│   ├── mvnw.cmd
│   └── pom.xml
│
├── frontend/
│   ├── infra/
│   │   └── Dockerfile
│   ├── src/
│   │   ├── app/                       # Rotas e páginas Next.js
│   │   ├── components/                # Componentes reutilizáveis
│   │   ├── lib/                       # API, sessão e utilitários
│   │   └── types/                     # Tipos da aplicação
│   ├── .env.example
│   └── package.json
│
├── docs/
│   ├── backend/                       # Guias técnicos dos módulos
│   ├── frontend/                      # Guia de estudo do front-end
│   ├── openapi/                       # Contratos da API
│   └── qa/                            # Plano de testes
│
├── docker-compose.yml                 # Stack completa de desenvolvimento
├── .env.example
├── CONTRIBUTING.md
└── README.md
```

---

## 💻 Pré-requisitos

Para executar a stack completa, tenha instalado:

- Git;
- Docker Engine ou Docker Desktop;
- Docker Compose v2.

Para executar serviços individualmente fora do Docker, também serão necessários:

- JDK 21;
- Node.js compatível com Next.js 14 (Node.js 18 ou superior);
- npm.

O serviço GraphHopper importa um recorte cartográfico na primeira inicialização. Reserve memória e espaço em disco suficientes para o Docker; o tempo inicial de preparação será maior do que nas inicializações seguintes.

## 🚀 Configuração e execução local

### 1. Clonar o repositório

```bash
git clone https://github.com/LandielDurans/POO-UNDB.git
cd POO-UNDB
```

### 2. Criar o arquivo de ambiente

Na raiz do projeto, copie o arquivo de exemplo:

**Linux/macOS/Git Bash**

```bash
cp .env.example .env
```

**Windows PowerShell**

```powershell
Copy-Item .env.example .env
```

Edite o `.env` e, obrigatoriamente, defina `JWT_SECRET` com uma chave própria de pelo menos 32 bytes. Uma forma de gerar uma chave é:

```bash
openssl rand -base64 48
```

O arquivo de exemplo também contém credenciais de desenvolvimento para o PostgreSQL. Altere-as se necessário e nunca utilize valores de desenvolvimento em produção.

Variáveis importantes:

| Variável | Finalidade |
|---|---|
| `DB_NAME` | Nome do banco PostgreSQL |
| `DB_USER` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `DB_PORT` | Porta local do PostgreSQL |
| `JWT_SECRET` | Chave obrigatória para assinatura dos JWTs |
| `SUPER_ADMIN_EMAIL` | E-mail opcional para provisionar o administrador inicial |
| `SUPER_ADMIN_PASSWORD` | Senha do administrador inicial, quando configurado |
| `FRONTEND_PORT` | Porta local do front-end |
| `BACKEND_PORT` | Porta local do back-end |
| `GRAPHHOPPER_PORT` | Porta local do motor de rotas |
| `OPENAPI_ENABLED` | Habilita a geração do documento OpenAPI |
| `SWAGGER_UI_ENABLED` | Habilita a interface Swagger UI |

### 3. Subir a aplicação completa

Na raiz do repositório:

```bash
docker compose up --build
```

A stack principal contém:

| Serviço | Endereço local | Função |
|---|---|---|
| Front-end | `http://localhost:3000` | Interface web |
| Back-end | `http://localhost:8080` | API Spring Boot |
| PostgreSQL | `localhost:5432` | Banco de dados |
| Mailpit | `http://localhost:8025` | Caixa de entrada de e-mails de desenvolvimento |
| GraphHopper | `http://localhost:8989` | Serviço de cálculo de rotas |

O SMTP do Mailpit fica disponível localmente na porta `1025`. Os e-mails de verificação enviados durante o desenvolvimento podem ser consultados na interface do Mailpit.

**Primeira inicialização do GraphHopper:** o contêiner baixa e importa o mapa configurado em `GRAPHHOPPER_OSM_URL`. O padrão do projeto utiliza o recorte do Maranhão. Enquanto a importação não terminar, as rotas podem responder temporariamente com `503 ROUTING_UNAVAILABLE`. O mapa e o grafo são mantidos em volume Docker para evitar novo download/importação a cada execução.

Para acompanhar os serviços:

```bash
docker compose ps
docker compose logs -f
```

Para acompanhar apenas o motor de rotas:

```bash
docker compose logs -f graphhopper
```

Para encerrar os serviços sem apagar os dados:

```bash
docker compose down
```

> **Atenção:** `docker compose down -v` também remove os volumes persistentes, incluindo os dados do banco e do GraphHopper. Use somente quando quiser apagar esses dados.

### 4. Criar o administrador inicial (opcional)

Para habilitar as operações administrativas desde o primeiro uso, configure no `.env`:

```dotenv
SUPER_ADMIN_EMAIL=admin@fuelfinder.local
SUPER_ADMIN_PASSWORD=DefinaUmaSenhaForte
SUPER_ADMIN_NAME=Super Admin
```

O provisionamento ocorre na inicialização e cria a conta somente se ela ainda não existir. Não use essa senha de exemplo em ambientes compartilhados ou de produção.

### 5. Executar os serviços individualmente (alternativa)

Se preferir executar o back-end e o front-end diretamente na máquina, suba primeiro PostgreSQL e Mailpit:

```bash
docker compose --env-file .env -f backend/infra/compose.dev.yml up -d postgres mailpit
```

Em seguida, inicie o back-end:

```bash
cd backend
```

Linux/macOS/Git Bash:

```bash
./mvnw spring-boot:run
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Em outro terminal, configure e execute o front-end:

```bash
cd frontend
npm install
```

Crie `frontend/.env.local` a partir de `frontend/.env.example` e confirme que `BACKEND_URL` aponta para `http://localhost:8080`.

```bash
npm run dev
```

A interface ficará disponível em `http://localhost:3000`.

**Observação:** o modo individual não inicia automaticamente o GraphHopper. Para testar o cálculo de rotas, inicie também o serviço correspondente pela stack principal ou configure uma instância compatível e ajuste `GRAPHHOPPER_URL`.

---

## 🔌 API disponível

A API utiliza o prefixo `/api/v1`. A tabela abaixo resume os grupos de endpoints encontrados nos controllers e nos guias técnicos do repositório.

### Identidade e autenticação

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| `POST` | `/api/v1/auth/register` | Público | Cadastra usuário local e inicia verificação de e-mail |
| `POST` | `/api/v1/auth/verify-email` | Público | Confirma o e-mail por token |
| `POST` | `/api/v1/auth/login` | Público | Autentica e emite tokens |
| `POST` | `/api/v1/auth/refresh` | Público com refresh token | Renova a sessão |
| `POST` | `/api/v1/auth/logout` | Autenticado/refresh token | Encerra a sessão informada |
| `POST` | `/api/v1/auth/logout-all` | Autenticado | Encerra todas as sessões |
| `GET` | `/api/v1/users/me` | Autenticado | Consulta o perfil do usuário |

### Postos

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/stations?q=&page=&size=` | Público | Busca postos por texto |
| `GET` | `/api/v1/stations/{id}` | Público | Consulta detalhes de um posto |
| `GET` | `/api/v1/stations/nearby` | Usuário autenticado | Busca postos próximos por coordenadas e raio |
| `POST` | `/api/v1/admin/stations` | ADMIN | Cadastra posto |
| `PUT` | `/api/v1/admin/stations/{id}` | ADMIN | Atualiza dados do posto |
| `POST` / `DELETE` | `/api/v1/admin/stations/{id}/temporary-closure` | ADMIN | Fecha temporariamente / reabre |
| `POST` | `/api/v1/admin/stations/{id}/inactivation` | ADMIN | Inativa o posto |
| `GET` | `/api/v1/admin/stations` | ADMIN | Lista postos para administração |
| `GET` / `PUT` | `/api/v1/admin/stations/{id}/manager` | ADMIN | Consulta ou vincula/substitui gerente |
| `POST` | `/api/v1/admin/stations/{id}/manager/removal` | ADMIN | Remove o vínculo de gerente |
| `GET` | `/api/v1/manager/station` | Gerente | Consulta o próprio posto |
| `POST` / `DELETE` | `/api/v1/manager/station/temporary-closure` | Gerente | Fecha temporariamente / reabre o próprio posto |
| `GET` | `/api/v1/manager/station/audit` | Gerente | Consulta auditoria do posto |

### Combustíveis e preços

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/stations/{id}/fuels` | Público | Consulta preços e disponibilidade |
| `GET` | `/api/v1/stations/{id}/fuels/{fuel}/history?days=30` | Público | Consulta histórico de preços |
| `GET` | `/api/v1/stations/{id}/fuels/{fuel}/estimate?amount=100.00` | Público | Estima litros para um valor |
| `GET` | `/api/v1/manager/station/fuels` | Gerente | Consulta o cardápio do próprio posto |
| `PUT` | `/api/v1/manager/station/fuels/{fuel}/price` | Gerente | Publica ou atualiza preço |
| `POST` / `DELETE` | `/api/v1/manager/station/fuels/{fuel}/unavailability` | Gerente | Marca indisponibilidade / reativa |
| `GET` | `/api/v1/manager/station/fuels/audit` | Gerente | Consulta auditoria dos combustíveis |

Valores aceitos para `{fuel}`: `REGULAR_GASOLINE`, `PREMIUM_GASOLINE`, `DIESEL`, `DIESEL_S10` e `ETHANOL`.

### Navegação

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| `POST` | `/api/v1/navigation/routes` | Usuário autenticado | Calcula rota de carro até um posto |

A resposta de navegação inclui distância, duração estimada, geometria do trajeto, instruções em português e links externos para Google Maps e Waze quando aplicável.

### Documentação interativa

A documentação OpenAPI e o Swagger UI ficam desabilitados por padrão. Para habilitá-los, defina no `.env`:

```dotenv
OPENAPI_ENABLED=true
SWAGGER_UI_ENABLED=true
```

Com a aplicação em execução:

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Documento OpenAPI: `http://localhost:8080/v3/api-docs`

Os contratos versionados ficam em `docs/openapi/`.

---

## 🧪 Testes e integração contínua

### Back-end

Na raiz do repositório:

```bash
cd backend
./mvnw clean verify
```

No Windows:

```powershell
cd backend
.\mvnw.cmd clean verify
```

O ciclo `verify` executa as verificações Maven configuradas e os testes automatizados. Testes de integração que utilizam Testcontainers podem exigir Docker em execução.

### Front-end

Na raiz do repositório:

```bash
cd frontend
npm install
npm run lint
npm run build
```

### GitHub Actions

O workflow `.github/workflows/ci.yml` executa a verificação automatizada do back-end em eventos configurados no próprio arquivo, incluindo pushes e pull requests direcionados à branch `main`. Consulte o workflow para conferir os passos e os gatilhos exatos.

A presença desse workflow não significa, por si só, que exista deploy automático ou que todas as verificações do front-end estejam integradas à pipeline.

---

## 📚 Documentação complementar

| Documento | Conteúdo |
|---|---|
| `docs/backend/identity-guide.md` | Cadastro, autenticação, sessões, tokens e verificação de e-mail |
| `docs/backend/station-guide.md` | Cadastro, consulta, localização, estados dos postos e gestão de gerentes |
| `docs/backend/fuel-guide.md` | Preços, disponibilidade, histórico, plausibilidade e auditoria |
| `docs/backend/navigation-guide.md` | Cálculo de rotas, GraphHopper, respostas e tratamento de falhas |
| `docs/frontend/guia-de-estudo.md` | Organização e decisões do front-end |
| `docs/openapi/identity-v1.yaml` | Contrato OpenAPI de identidade |
| `docs/openapi/station-v1.yaml` | Contrato OpenAPI de postos |
| `docs/openapi/fuel-v1.yaml` | Contrato OpenAPI de combustíveis |
| `docs/openapi/navigation-v1.yaml` | Contrato OpenAPI de navegação |
| `docs/qa/plano-testes-cadastro.md` | Plano de testes do cadastro |
| `CONTRIBUTING.md` | Orientações para contribuição |

---

## 👥 Equipe

Os integrantes e as responsabilidades abaixo refletem a divisão de trabalho registrada na documentação do projeto. As responsabilidades podem ser ajustadas conforme a evolução das entregas.

| Integrante | Responsabilidade registrada |
|---|---|
| José Dominick | Liderança técnica, arquitetura, organização do domínio e revisão de código |
| Landiel Durans | Desenvolvimento do back-end e persistência |
| João Marcelo | Desenvolvimento do front-end e experiência de usuário |
| Luiz Gabriel | Qualidade e testes |
| Higor Gabriel | Infraestrutura, Docker e automação |

---

## 🤝 Contribuição

As contribuições devem seguir as orientações de `CONTRIBUTING.md`. Antes de abrir um pull request:

1. mantenha o escopo da alteração claro;
2. respeite a separação entre domínio, aplicação e adaptadores;
3. adicione ou atualize testes para as regras afetadas;
4. execute as verificações pertinentes;
5. atualize os guias técnicos e contratos OpenAPI quando necessário;
6. descreva no pull request o problema, a solução e como validar a mudança.

Não inclua senhas reais, tokens, arquivos `.env` locais, dados pessoais ou outras credenciais no repositório.

---

## 🗺️ Próximas etapas

As próximas evoluções devem priorizar a consistência entre domínio, API, interface e documentação. Entre os pontos de evolução estão:

1. ampliar a integração das operações de gestão de postos, gerentes e combustíveis com a interface web;
2. evoluir a experiência de comparação considerando preço, distância e custo estimado do deslocamento;
3. avaliar uma integração oficial de dados de referência de preços, como a ANP, mantendo a política de plausibilidade desacoplada da fonte;
4. ampliar testes de ponta a ponta para os fluxos completos de motorista, administrador e gerente;
5. melhorar observabilidade, tratamento de falhas e documentação operacional;
6. manter diagramas de domínio, arquitetura e contratos sincronizados com a implementação.

Esses itens são propostas de evolução, não declarações de funcionalidades já concluídas.

---

## 📄 Licença

Não foi identificada uma licença de código aberto na raiz do repositório analisado. Antes de permitir reutilização ou redistribuição, a equipe deve definir e incluir a licença apropriada, conforme as orientações da instituição e dos autores.

---

<p align="center">
  Desenvolvido como projeto acadêmico de Programação Orientada a Objetos — UNDB.
</p>
