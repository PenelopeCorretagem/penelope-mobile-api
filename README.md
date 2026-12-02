# Penelope Mobile API

Backend Java 21 da aplicação Penelope Mobile. Uma única aplicação Spring Boot fornece
autenticação, anúncios, favoritos, notificações, perfil e interpretação de pesquisa por IA.

## Funcionalidades

- Autenticação JWT, validação de sessão, recuperação e redefinição de senha.
- Consulta do catálogo de anúncios e detalhes de um imóvel.
- Gestão de perfil e favoritos autenticados.
- Caixa de entrada de notificações do usuário.
- Interpretação opcional de pesquisas imobiliárias com Gemini.
- Actuator e documentação OpenAPI.
- Perfil `dev` configurado para banco H2 em memória; as migrações Flyway definem o schema.

Rotas de negócio usam o contexto `/api`, por exemplo:

- `POST /api/v1/auth/login` e `POST /api/v1/auth/validate-access-token`
- `GET /api/v1/advertisements` e `GET /api/v1/advertisements/{id}`
- `GET /api/v1/users/me` e `PATCH /api/v1/users/me`
- `GET /api/v1/users/me/favorites`, `PUT` e `DELETE /api/v1/users/me/favorites/{advertisementId}`
- `GET /api/v1/users/me/notifications`
- `GET /api/v1/market-trends/neighborhoods` e `GET /api/v1/market-trends/neighborhoods/{key}`
- `GET /api/actuator/health`
- `GET /api/swagger-ui/index.html`

### Pesquisa de imóveis com IA

`POST /api/v1/property-search/interpret` recebe a transcrição da fala e os catálogos de
cidade, região e tipo de anúncio enviados pelo app, e retorna filtros estruturados. A rota
é pública porque não acessa dados pessoais nem anúncios; a resposta segue o envelope de
erros padrão da API.

A interpretação não consulta nem retorna imóveis. Cidade, região e tipo ficam limitados aos
valores do catálogo informado. Dormitórios significam mínimo, preço significa máximo em
reais, bairro não é convertido em região e casa/apartamento permanece termo de pesquisa.
O app reconhece a fala no dispositivo/navegador e envia apenas a transcrição textual; os
filtros retornados podem ser revisados e são aplicados localmente aos anúncios carregados
pela API.

Quando há falha de conexão, timeout ou o Gemini responde com HTTP 400, 408, 429 ou 5xx,
essa rota devolve HTTP 200 com termo vazio, tipo `TODOS`, ordenação `distance`
e os demais filtros nulos. O app deve substituir os filtros anteriores pelos
recebidos para mostrar todos os anúncios ativos. A chamada ao Gemini usa até
3 segundos para conectar e 8 segundos de espera pela leitura. Uma transcrição
vazia enviada pelo app continua recebendo HTTP 400 na validação da API.

A chamada ao Gemini usa `store: false`. A chave permanece exclusivamente no backend, nunca
no app ou no bundle público.

## Tendências anuais por bairro

Configure `TRENDS_ENABLED=true`, `TRENDS_DB_URL`, `TRENDS_DB_USER` e
`TRENDS_DB_PASSWORD` para ler o MySQL do projeto `penelope-data-intelligence`.
No host, a URL padrão do Compose do ETL é `jdbc:mysql://localhost:3307/penelope_etl`.
O usuário da API precisa de `SELECT` em `itbi_trend_run` e `itbi_neighborhood_year`.
No projeto Python, aplique a migration Alembic `0012` ou superior e execute
`calculate-itbi-trends` antes de consultar a API.

As duas rotas usam `Authorization: Bearer <token>`. Use a primeira para buscar
`neighborhoods` com `key` e `name`. Passe a chave para a segunda rota. Por
exemplo, `GET /api/v1/market-trends/neighborhoods/TATUAPE`. Ambas retornam
`snapshot` com ID, versão da regra, intervalo e corte dos pagamentos. A API
prioriza a regra ampliada `itbi-apartments-v2` e aceita `itbi-apartments-v1`
quando não há execução v2 com variação anual disponível. Dentro de cada regra,
prioriza o ano inicial mais antigo, ano final mais recente, maior corte de
pagamentos e maior ID. Os bairros são lidos da execução escolhida; o frontend
deve preencher seu seletor a partir da lista retornada.

A consulta de bairro retorna `neighborhood` e `years`, em ordem crescente
por ano. Cada ano traz `sampleCount`, `medianPriceSqm` em reais por m²
cadastrado, `comparisonYear`, `nominalChangePct`, `status` e
`comparisonStatus`. Quando faltar amostra ou cobertura, preserve os valores
`null` e os estados de disponibilidade ao montar a tela.

- `400 INVALID_TREND_NEIGHBORHOOD` para uma chave inválida.
- `403` quando a API rejeitar a autenticação da requisição.
- `404 TREND_NEIGHBORHOOD_NOT_FOUND` para um bairro sem série na execução selecionada.
- `503 MARKET_TRENDS_UNAVAILABLE` quando a leitura estiver desabilitada, faltar uma execução com comparação ou falhar a consulta ao MySQL.

## Requisitos

- JDK 21.
- Maven 3.9 ou superior.
- Chave Gemini para habilitar interpretação real; o restante da API funciona sem ela.

## Configuração local

Na raiz deste projeto, crie o `.env` local baseado no exemplo:

```powershell
Copy-Item .env.example .env
```

Configure os valores necessários:

- `GEMINI_API_KEY`: chave Gemini; mantenha-a local e não a compartilhe.
- `GEMINI_MODEL`: modelo de interpretação; o padrão é `gemini-3.6-flash`.
- `SERVER_PORT`: porta HTTP da API unificada; padrão `8080`.
- `JWT_API_KEY`: segredo para assinatura JWT. Configure um valor aleatório forte antes de
  usar os fluxos autenticados.
- `CORS_ALLOWED_ORIGINS`: origens Web permitidas pela API.
- `APP_FRONTEND_URL`: endereço usado nos links de redefinição de senha.
- `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME` e
  `SPRING_MAIL_PASSWORD`: configuração SMTP para envio de e-mails de recuperação.

O [application.yml](src/main/resources/application.yml) importa `.env` como configuração
local e mapeia `GEMINI_API_KEY` e `GEMINI_MODEL` para as propriedades Spring
`app.ai-search.gemini.api-key` e `app.ai-search.gemini.model`. Variáveis de ambiente do
processo podem sobrescrever os valores do arquivo. O `.env` real é ignorado pelo Git;
compartilhe apenas `.env.example`. O perfil `dev`, ativo por padrão, usa H2 em memória.

O app mobile tem seu próprio `.env`: o Expo não lê o arquivo do backend. Configure
`EXPO_PUBLIC_API_BASE_URL` com o endereço desta API incluindo `/api`; a mesma base serve
para o endpoint de pesquisa com IA. Para Android Emulator, use `10.0.2.2` no lugar de
`localhost`; em dispositivo físico, use o IP da máquina na rede local.

## Build e execução

Execute os comandos Maven na raiz deste projeto.

### Compilar e testar

```powershell
mvn clean verify
```

Compila a aplicação em Java 21 e executa os testes automatizados, incluindo os testes da
interpretação de pesquisa com Gemini simulado.

### Empacotar

```powershell
mvn package
```

O build produz um único artefato executável:

```text
target/penelope-mobile-api-1.0-SNAPSHOT.jar
```

### Iniciar a API

```powershell
java -jar target\penelope-mobile-api-1.0-SNAPSHOT.jar
```

A API usa a porta configurada em `SERVER_PORT` (padrão `8080`) e o contexto `/api`. Não há
um segundo servidor ou JAR para a pesquisa por IA. Sem `GEMINI_API_KEY`, a API inicia
normalmente e somente a interpretação responde HTTP 503.

### Verificar e chamar os endpoints

```powershell
Invoke-RestMethod http://localhost:8080/api/actuator/health
```

Envie um `POST` JSON para `http://localhost:8080/api/v1/property-search/interpret`:

```powershell
$body = @{
  transcript = "Apartamento com pelo menos dois quartos até 500 mil"
  cities = @("São Paulo")
  regions = @("Centro")
  propertyTypes = @("TODOS", "LANCAMENTO", "DISPONIVEL", "EM_OBRAS")
} | ConvertTo-Json

Invoke-RestMethod `
  -Uri "http://localhost:8080/api/v1/property-search/interpret" `
  -Method Post `
  -ContentType "application/json" `
  -Body $body
```

## CI/CD

O workflow [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml) roda em todo pull
request para a `main`, em todo push na `main` e manualmente (`workflow_dispatch`):

1. **Build & testes**: verifica se não há versões de migration Flyway duplicadas, executa
   `mvn verify` com JDK 21 e publica o JAR e os relatórios de teste como artefatos.
2. **Smoke test (MySQL + Flyway)**: sobe a API contra um MySQL 8 real, aplicando as migrations
   e validando o mapeamento JPA, e aguarda `/api/actuator/health` responder `UP`.
3. **Publicar build da main**: somente em push na `main`, cria uma release `build-<n>` com o JAR.

O Dependabot ([`.github/dependabot.yml`](.github/dependabot.yml)) abre PRs semanais de
atualização de dependências Maven e GitHub Actions.

## Estrutura

- `src/main/java/.../auth`: autenticação e perfil.
- `src/main/java/.../catalog`: catálogo de anúncios.
- `src/main/java/.../favorite`: favoritos.
- `src/main/java/.../notification`: notificações.
- `src/main/java/.../search`: endpoint Spring de interpretação e integração Gemini.
- `src/main/java/.../shared`: componentes compartilhados da API.
- `src/main/resources/db/migration`: migrações Flyway.
- `src/test`: testes automatizados.

## Insígnias (notas 0 a 10)

`GET /api/v1/estates/{estateId}/badges` (autenticado) retorna sempre as sete
insígnias, em ordem fixa: `EDUCATION`, `HEALTH_PRIMARY_CARE`,
`HEALTH_GENERAL_HOSPITAL`, `GREEN_PARK_NEARBY`, `TRANSPORT_BUS_NEARBY`,
`TRANSPORT_RAIL_NEARBY` e `SAFETY_OCCURRENCES`. As notas são `score / 10`
com uma casa decimal (79 → 7,9) e são calculadas pelo projeto
`penelope-data-intelligence` para `empreendimento.id`; a API só lê o banco
analítico em modo somente leitura. Imóvel inexistente ou inativo retorna 404.

Cada item traz `type`, `label`, `score` (0-10, ou `null`), `granted`, `status`
(`CALCULATED` ou `UNAVAILABLE`), `reason` (`NOT_CALCULATED`, `NO_COORDINATES`,
`OUT_OF_COVERAGE`, `LOW_PRECISION`, `SOURCE_ERROR`, `DISABLED`...),
`explanation` em pt-BR e `evidence` com score bruto, fonte, execução, datas e
medidas. `granted` é independente da nota. Um resultado binário legado sem
nota mantém `CALCULATED`, com `reason=SCORE_PENDING`. Segurança é identificada
como histórica, com ano e cobertura das coordenadas.

O mobile lê `estate.id` no detalhe do anúncio e consulta esta rota com o token.
O detalhe preserva `estate.educationBadge` e `estate.healthBadges` para
consumidores anteriores; o score legado de educação continua 0–100. A
listagem não carrega insígnias. Veja o [contrato OpenAPI](docs/openapi-insignias.yaml).

No projeto Python, aplique a migration `0011` e recalcule as categorias antes
de habilitar a leitura. Configure `BADGES_ENABLED=true`, `BADGES_DB_URL`, `BADGES_DB_USER` e
`BADGES_DB_PASSWORD`. No MySQL local do projeto Python, a URL para a API
executada no host é `jdbc:mysql://localhost:3307/penelope_etl`. Com a
integração desligada, todas as insígnias retornam `UNAVAILABLE/DISABLED`.
Veja também `../penelope-data-intelligence/docs/fluxo-completo-insignia-educacao.md`.
