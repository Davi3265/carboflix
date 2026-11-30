# CarboFlix: Flyway, entidades, autenticação JWT, CRUD de Usuario e Perfil e Swagger

Entrega de 24/09/2026: criação do banco pelo Flyway e mapeamento das entidades JPA, conforme o DER do documento de análise do CarboFlix.

Entrega de 01/10/2026 (Aula 9): autenticação e autorização com Spring Security + JWT, seguindo a demonstração do professor em aula, adaptada para a entidade `Usuario` e o pacote `com.example.demo` já existentes no projeto.

Entrega de 08/10/2026 (Aula 10): aplicação das camadas Controller/Service/Repository. A `main` já contém as partes de `Usuario`, `Categoria` e `Avaliacao`, além da infraestrutura compartilhada (`GlobalExceptionHandler` e documentação Swagger/OpenAPI). Esta contribuição de Davi acrescenta somente o CRUD de `Perfil`, com sua interface de documentação. A parte de `Filme` é responsabilidade de Kauan. Veja as seções de Usuario e [Perfil](#crud-de-perfil-aula-10--davi).

Projeto acadêmico do grupo CarboFlix em Java 21 e Spring Boot 4.1.1, conforme o starter do Spring Initializr, com Spring Web, JPA, Flyway e PostgreSQL. Utiliza Maven Wrapper 3.9.16, pacote `com.example.demo` e classe `DemoApplication`.

## Conteúdo desta etapa

- Seis migrations SQL com tabelas, chaves primárias, estrangeiras e relacionamento N:N.
- Cinco entidades: `Usuario`, `Perfil`, `Filme`, `Categoria` e `Avaliacao`.
- Enum `TipoPerfil`: `ADULTO` e `INFANTIL`.
- Configuração PostgreSQL + Flyway com `spring.jpa.hibernate.ddl-auto=validate`.

O escopo desta primeira entrega era o banco e seu mapeamento; CRUDs, controllers, serviços, DTOs e autenticação vieram nas entregas seguintes (Aula 9 e Aula 10, descritas mais abaixo). Spring Web foi mantido desde esta etapa para essa evolução.

## Dependências

Dependências utilizadas nesta etapa:

| Dependência | Função |
| --- | --- |
| `spring-boot-starter-data-jpa` | JPA e Hibernate |
| `spring-boot-starter-flyway` | Executar migrations na inicialização |
| `flyway-database-postgresql` | Suporte do Flyway ao PostgreSQL |
| `postgresql` | Driver JDBC |
| Starters de teste JPA e Flyway | Suporte a testes |

As entidades possuem construtor vazio, getters e setters explícitos. Não foi necessário acrescentar Lombok.

## Scripts

Todos estão em `src/main/resources/db/migration`:

| Versão | Arquivo | Conteúdo |
| --- | --- | --- |
| 1 | `V1__criar_tabela_usuario.sql` | Usuário e e-mail único |
| 2 | `V2__criar_tabela_perfil.sql` | Perfil e FK para usuário |
| 3 | `V3__criar_tabela_filme.sql` | Filme |
| 4 | `V4__criar_tabela_categoria.sql` | Categoria |
| 5 | `V5__criar_tabela_filme_categoria.sql` | Associação N:N com PK composta |
| 6 | `V6__criar_tabela_avaliacao.sql` | Avaliação e FKs para perfil e filme |
| 7 | `V7__adicionar_constraints_avaliacao.sql` | Avaliação única por perfil e filme; nota de 1 a 5 |
| 8 | `V8__criar_tabela_recomendacao.sql` | Histórico das recomendações de filmes (IA ou regras) |

A ordem garante que as tabelas referenciadas existam antes das chaves estrangeiras. A tabela `flyway_schema_history` é gerenciada pelo próprio Flyway.

Em `V1__criar_tabela_usuario.sql`, `V` indica uma migration versionada, `1` é a versão e `__` são dois sublinhados. O trecho depois de `__` é uma descrição e não determina a ordem de execução. A extensão continua sendo `.sql`.

Depois que uma migration for aplicada, preserve seu nome e conteúdo. Novas alterações devem ser feitas em `V7__descricao.sql`, `V8__descricao.sql` e assim por diante.

## Entidades

Pacote: `src/main/java/com/example/demo/entity`.

| Relação do DER | Atributo Java | Implementação |
| --- | --- | --- |
| Usuário 1:N Perfil | `Perfil.usuario` | `@ManyToOne`, coluna `usuario_id` |
| Perfil 1:N Avaliação | `Avaliacao.perfil` | `@ManyToOne`, coluna `perfil_id` |
| Filme 1:N Avaliação | `Avaliacao.filme` | `@ManyToOne`, coluna `filme_id` |
| Filme N:N Categoria | `Filme.categorias` | `@ManyToMany` e `@JoinTable` |

As relações 1:N são mapeadas pelo lado da chave estrangeira. Não é necessário declarar coleções inversas para representar esses vínculos. `filme_categoria` não precisa de classe própria porque só armazena as duas FKs, usadas como chave primária composta.

Os nomes das colunas seguem o DER. `Perfil.tipo` corresponde a `tipo_perfil`; `nomePerfil`, a `nome_perfil`. IDs usam `Long`/`BIGINT` e `GenerationType.IDENTITY`. Datas usam `LocalDateTime`/`TIMESTAMP`; `sinopse` e `comentario` usam `TEXT`. O campo `criadoEm` recebe a data atual ao persistir a entidade e também tem valor padrão no banco.

O DER não informa os comprimentos dos `VARCHAR`. Foram definidos tamanhos iguais no SQL e nas entidades: nomes 120; e-mail 254; hash 255; papel 30; título 200; classificação e tipo de perfil 20; URLs 500; descrição de categoria 255. Descrição, URLs, sinopse e comentário são opcionais.

Somente o e-mail recebeu a restrição única prevista no DER. Não foi acrescentada unicidade para categorias ou avaliações por perfil/filme. A escala da nota não foi definida no documento, portanto foi preservado apenas o tipo inteiro. Não há exclusão em cascata nem regras extras de limite de perfis.

`senhaHash` corresponde à coluna `senha_hash`. O cadastro e o processamento da senha com BCrypt serão implementados na etapa de cadastro; esta entrega não insere usuários nem dados de exemplo.

## Rodar no Windows

1. Use **JDK 21** e PostgreSQL. O enunciado indica PostgreSQL 12 a 17; PostgreSQL 16 pode ser usado para a demonstração. Confira `java -version`.
2. Após clonar o repositório, abra a pasta do projeto, onde está o `pom.xml`.
3. No pgAdmin, crie um banco vazio. Não crie as tabelas manualmente:

```sql
CREATE DATABASE carboflix;
```

4. Abra o PowerShell na pasta do projeto, onde está o `pom.xml`, e execute:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/carboflix"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "SUA_SENHA_DO_POSTGRES"
.\mvnw.cmd spring-boot:run
```

Troque `SUA_SENHA_DO_POSTGRES` pela senha da sua instalação. Para usar outro banco vazio, altere o nome no final da URL. As variáveis valem para esse terminal. Na IDE, configure as mesmas variáveis na execução de `DemoApplication` e selecione o JDK 21. A primeira execução do Maven precisa de internet.

O Flyway executa as seis migrations; depois o Hibernate valida o mapeamento. Como Spring Web está presente, o servidor inicia na porta 8080. Abrir `/` no navegador retorna 404 nesta etapa, pois não há controller ou página inicial.

Não coloque a senha real no GitHub. A senha do exemplo do professor não foi copiada para o projeto.

## Configuração da Aula 8

```properties
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=true
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
```

O arquivo do professor usava `spring.flyway.enable`; a propriedade correta é **`spring.flyway.enabled`**. O Flyway altera o banco pelas migrations, e o Hibernate apenas confere a estrutura. O projeto mantém `validate`; não usa Hibernate para criar ou atualizar tabelas.

## Conferir no banco

Após iniciar a aplicação, execute no pgAdmin:

```sql
SELECT version, description, script, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Devem aparecer as versões **1 a 6**, todas com `success = true`.

```sql
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
ORDER BY table_name;
```

Devem existir `usuario`, `perfil`, `filme`, `categoria`, `filme_categoria`, `avaliacao` e `flyway_schema_history`.

## Compilar e testar

Para compilar sem conexão com banco:

```powershell
.\mvnw.cmd -DskipTests package
```

Para executar o teste original `DemoApplicationTests`, crie um banco separado e vazio:

```sql
CREATE DATABASE carboflix_test;
```

Com as variáveis de usuário e senha já configuradas:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/carboflix_test"
.\mvnw.cmd test
$env:DB_URL = "jdbc:postgresql://localhost:5432/carboflix"
```

O teste inicia o contexto Spring: o Flyway aplica as migrations e o Hibernate valida as entidades. Compilar com `-DskipTests` não executa essa verificação de banco.

## Equipe e responsabilidades

| Integrante | Responsabilidade |
| --- | --- |
| Gustavo Borges Pessi | Usuário |
| Davi D'Stefani | Perfil |
| Kauan Rosso | Filme |
| Nicolas Frezza | Categoria e Avaliação |

A escrita das migrations Flyway é uma responsabilidade compartilhada. Nesta etapa, a contribuição de cada integrante se concentra nos scripts e nas entidades correspondentes; as operações CRUD serão implementadas nas próximas entregas.

## Trabalho no GitHub

1. Atualize sua cópia da branch `main` antes de iniciar uma alteração.
2. Crie uma branch para sua tarefa, como `feature/perfil`.
3. Faça commits individuais com mensagens que descrevam as alterações realizadas.
4. Envie a branch e abra um pull request para revisão do grupo antes de integrar à `main`.

Preserve o histórico e as contribuições dos colegas. Não envie `target/`, arquivos locais de IDE ou senhas. Depois que uma migration for aplicada, mantenha seu nome e conteúdo; alterações do banco devem entrar em uma nova versão SQL.

## Autenticação com Spring Security + JWT (Aula 9)

A entidade `Usuario` já existia desde a Aula 8 (tabela `usuario`, migration `V1`). Nesta etapa ela passou a implementar `UserDetails`, e foram adicionados os pacotes abaixo em `src/main/java/com/example/demo`:

| Pacote/arquivo | Função |
| --- | --- |
| `repository/UsuarioRepository.java` | `findByEmail` e `existsByEmail`, usados no login/cadastro |
| `dto/request/LoginRequest.java`, `RegisterUserRequest.java` | Dados de entrada validados com Bean Validation (`@NotBlank`, `@Email`, `@Size`) |
| `dto/response/LoginResponse.java`, `RegisterUserResponse.java` | Dados de saída (nunca devolvemos a entidade `Usuario` direto) |
| `config/SecurityConfig.java` | Define as rotas públicas/privadas, desliga sessão (STATELESS) e CSRF, registra o filtro JWT |
| `config/AuthConfig.java` | `UserDetailsService` — busca o `Usuario` pelo e-mail para o Spring Security autenticar |
| `config/TokenConfig.java` | Gera e valida o token JWT (biblioteca `com.auth0:java-jwt`) |
| `security/JwtAuthenticationFilter.java` | Filtro que lê o header `Authorization: Bearer`, valida o token e autentica a requisição |
| `controller/AuthController.java` | Endpoints `POST /auth/register` e `POST /auth/login` |
| `controller/TesteController.java` | `GET /test`, endpoint protegido só para conferir se o token está funcionando |

Não foi necessária uma nova migration: a tabela `usuario` da Aula 8 já tinha todas as colunas (`email`, `senha_hash`, `role`) usadas pela autenticação.

### Rotas

| Rota | Autenticação | Descrição |
| --- | --- | --- |
| `POST /auth/register` | Pública | Cria um usuário (senha criptografada com BCrypt) |
| `POST /auth/login` | Pública | Autentica e devolve um token JWT válido por 24h |
| `GET /test` | **Exige token** | Só responde 200 com um `Authorization: Bearer <token>` válido |
| Qualquer outra rota | Exige token | Regra padrão (`anyRequest().authenticated()`) |

### Exemplo de uso (curl)

```bash
# 1) Registrar usuário
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"nome":"Gustavo","email":"gustavo@carboflix.com","senha":"123456"}'

# resposta 201:
# {"nome":"Gustavo","email":"gustavo@carboflix.com"}

# 2) Login
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"gustavo@carboflix.com","senha":"123456"}'

# resposta 200:
# {"token":"eyJhbGciOiJIUzI1NiJ9..."}

# 3) Chamar rota protegida com o token recebido
curl http://localhost:8080/test \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9..."

# resposta 200: "Testando segurança do CarboFlix!"
# sem o header, ou com token inválido/expirado: 401
```

### Variável de ambiente nova

```powershell
$env:JWT_SECRET = "uma-chave-bem-grande-e-secreta"
```

Se `JWT_SECRET` não for definida, é usado o valor padrão de `application.properties` (`jwt.secret`) — suficiente para rodar localmente, mas deve ser trocado antes de qualquer deploy real.

### Diferenças em relação à demonstração do professor

- A entidade de autenticação é a própria `Usuario` do CarboFlix (campos `nome`, `email`, `senhaHash`, `role`), não uma classe `User` separada — então os DTOs usam os mesmos nomes em português (`nome`, `senha`) em vez de `name`/`password`.
- `getUsername()` devolve o `email` (não o nome), pois é o e-mail que é usado para logar.
- Foi criado o `JwtAuthenticationFilter`, que valida o token em cada requisição — essa parte ainda não tinha sido fechada em aula (o método `login` do professor retornava `null`); aqui o login já devolve o token e as rotas protegidas já validam esse token de verdade.
- `/auth/register` responde `409 Conflict` se o e-mail já existir, e `/auth/login` responde `401 Unauthorized` com uma mensagem clara em vez de erro 500.

## CRUD de Usuario, tratamento de erro e Swagger (Aula 10)

Até a Aula 9, `Usuario` tinha camada parcial: o `AuthController` só criava conta e autenticava, sem `GET`/`PUT`/`DELETE`. Esta branch fecha essa parte (a responsabilidade do Usuario no grupo) e acrescenta duas peças de infraestrutura compartilhada que o restante dos Controllers (Perfil, Filme, Categoria, Avaliacao, cada um no PR do colega responsável) também vai usar: tratamento de erro centralizado e documentação Swagger.

### CRUD de Usuario

| Arquivo | Função |
| --- | --- |
| `service/UsuarioService.java` | Regra de negócio: cadastro (usado pelo `AuthController`), busca, atualização (e-mail duplicado é rejeitado, senha só muda se enviada) e remoção |
| `controller/UsuarioController.java` | `GET /usuarios`, `GET /usuarios/{id}`, `PUT /usuarios/{id}`, `DELETE /usuarios/{id}` |
| `dto/request/UpdateUsuarioRequest.java` | Nome e e-mail obrigatórios; senha opcional (só altera se vier preenchida) |
| `dto/response/UsuarioResponse.java` | Nunca expõe `senhaHash` |

`AuthController` passou a delegar a criação de conta para `UsuarioService.registrar(...)` em vez de acessar o `UsuarioRepository` direto — assim a checagem de e-mail duplicado fica num único lugar.

`GET /usuarios` devolve somente a conta autenticada. Buscar, atualizar ou remover outro id retorna 404, seguindo o mesmo critério de propriedade de Perfil. Os DTOs limitam nome a 120 caracteres e e-mail a 254, conforme o banco. Cadastro e login continuam públicos.

### Tratamento de erro centralizado (`GlobalExceptionHandler`)

Antes desta entrega, só o `AuthController` tratava algo (`BadCredentialsException`, só para o login). Agora `exception/GlobalExceptionHandler.java` (`@RestControllerAdvice`) cobre qualquer Controller da API — inclusive os que o resto do grupo for fechando:

| Situação | Status | Exceção lançada pelo Service |
| --- | --- | --- |
| `@Valid` rejeita o DTO | 400 | — (Spring lança `MethodArgumentNotValidException` antes de chegar no Service) |
| Parâmetro com tipo inválido (ex.: id não numérico) | 400 | — (`MethodArgumentTypeMismatchException`) |
| JSON malformado ou enum inválido | 400 | — (`HttpMessageNotReadableException`) |
| Recurso não encontrado (ou não pertence à conta) | 404 | `exception.RecursoNaoEncontradoException` |
| Regra de negócio violada (ex.: e-mail já cadastrado) | 409 | `exception.RegraNegocioException` |
| Exclusão bloqueada por FK (ex.: registro vinculado a outro) | 409 | — (`DataIntegrityViolationException`) |
| Token ausente ou inválido em rota protegida | 401 | — (`ApiAuthenticationEntryPoint`, no filtro de segurança) |
| E-mail/senha inválidos no login | 401 | — (`BadCredentialsException`, lançada pelo `AuthenticationManager`) |
| Qualquer outro erro não previsto | 500 | — |

Todo erro vem no mesmo formato (`ErroResponse`/`ErroValidacaoResponse`, em `dto/response`), por exemplo:

```json
{"status":409,"mensagem":"E-mail já cadastrado.","timestamp":"2026-10-08T21:00:00"}
```

Pra usar nos Services das outras entidades, basta lançar `new RecursoNaoEncontradoException("...")` ou `new RegraNegocioException("...")` — o handler cuida do resto.

### Swagger / OpenAPI

Seguindo a aula sobre documentação de API (springdoc-openapi, `@Tag`, `@Operation`, `@ApiResponses`):

| Arquivo | Função |
| --- | --- |
| `pom.xml` | Dependência `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.1.1` |
| `config/OpenAPIConfig.java` | Informações da API e o esquema de segurança Bearer/JWT (botão "Authorize" no Swagger UI) |
| `config/SecurityConfig.java` | `/swagger-ui.html`, `/swagger-ui/**` e `/v3/api-docs/**` liberados (`permitAll()`) |
| `doc/AuthControllerDoc.java`, `doc/UsuarioControllerDoc.java`, `doc/CategoriaControllerDoc.java`, `doc/AvaliacaoControllerDoc.java` | Interfaces com `@Tag` (uma por Controller) e `@Operation`/`@ApiResponses` por endpoint |

O Controller implementa a interface `*Doc` (ex.: `AuthController implements AuthControllerDoc`) e herda as anotações do Swagger — as anotações de mapeamento HTTP (`@PostMapping`, `@RequestBody`, `@Valid`) continuam só no Controller, pra não misturar documentação com a lógica da rota. Cada colega responsável por uma entidade deve criar sua própria `*ControllerDoc` (ex.: `PerfilControllerDoc`, `FilmeControllerDoc`) seguindo o mesmo padrão.

Com a aplicação rodando, a documentação interativa fica em `http://localhost:8080/swagger-ui.html` (clique em "Authorize" e cole **só o token** JWT obtido em `POST /auth/login`, sem a palavra `Bearer`, pra testar as rotas protegidas direto pela interface — o esquema `bearerAuth` é do tipo HTTP Bearer e o Swagger UI já monta o header `Authorization: Bearer <token>`; colar `Bearer <token>` gera `Bearer Bearer ...` e a API responde 401).

As respostas de erro documentadas usam os mesmos DTOs do `GlobalExceptionHandler`/`ApiAuthenticationEntryPoint`: `ErroResponse` para 400 (id ou JSON inválido), 401, 404 e 409, e `ErroValidacaoResponse` quando o 400 vem de campos inválidos no corpo (`@Valid`).

## CRUD de Perfil (Aula 10 — Davi)

Implementação baseada nos arquivos de Perfil do ZIP `carboflix-camadas-aula10.zip`, preparada sobre a `main` após os PRs #2 e #3 do grupo. Segue o padrão Controller → Service → Repository, DTOs validados e interface `doc/PerfilControllerDoc`, que concentra as anotações Swagger. Não foi necessária alteração de entidade, dependência, configuração compartilhada ou migration; `ddl-auto=validate` permanece.

| Arquivo | Responsabilidade |
| --- | --- |
| `repository/PerfilRepository.java` | Consulta perfis pelo usuário, busca por id e usuário, contagem por conta |
| `service/PerfilService.java` | CRUD, vínculo com a conta autenticada e limite de perfis |
| `controller/PerfilController.java` | Rotas HTTP e conversão para `PerfilResponse` |
| `dto/request/CreatePerfilRequest.java` | Entrada de cadastro: nome, avatar opcional e tipo |
| `dto/request/UpdatePerfilRequest.java` | Entrada de atualização: nome, avatar opcional e tipo |
| `dto/response/PerfilResponse.java` | Saída sem entidade Usuario ou senha |
| `doc/PerfilControllerDoc.java` | Documentação Swagger no padrão das interfaces do grupo |

### Rotas de Perfil

| Método | Rota | Resultado |
| --- | --- | --- |
| GET | `/perfis` | 200: lista dos perfis da conta autenticada |
| GET | `/perfis/{id}` | 200: perfil da conta; 404: ausente na conta |
| POST | `/perfis` | 201: perfil criado |
| PUT | `/perfis/{id}` | 200: perfil atualizado |
| DELETE | `/perfis/{id}` | 204: perfil removido |

Todas exigem JWT. O usuário vem de `@AuthenticationPrincipal`, preenchido pelo filtro JWT existente; não existe `usuarioId` no DTO de entrada. Buscar, atualizar ou excluir um perfil de outra conta retorna 404. Os dados de entrada são validados (`nomePerfil` obrigatório, até 120 caracteres; `avatarUrl` opcional, até 500; `tipo` obrigatório, ADULTO ou INFANTIL).

O limite padrão é de cinco perfis por conta, conforme a referência. Pode ser alterado pela propriedade `app.perfis.limite-por-conta` na execução, sem mudança de código:

```powershell
# Opcional: configurar outro limite de perfis para a execução local.
$env:APP_PERFIS_LIMITE_POR_CONTA = "5"
```

O sexto cadastro retorna 409 com o limite padrão. Excluir um perfil com avaliações vinculadas também pode retornar 409, pelo tratamento de integridade compartilhado; não há exclusão em cascata.

Depois de registrar uma conta e obter o token em `/auth/login`, no Swagger clique em **Authorize**, informe somente o token JWT (sem o prefixo `Bearer`) e use o grupo **Perfil**. Exemplo de corpo para POST e PUT:

```json
{
  "nomePerfil": "Davi",
  "avatarUrl": null,
  "tipo": "ADULTO"
}
```

A contribuição inclui testes de Perfil para as regras do Service e o contrato HTTP (DTO de saída, validação e erro 404). Esses testes usam mocks e não precisam de PostgreSQL:

```powershell
.\mvnw.cmd "-Dtest=PerfilServiceTests,PerfilControllerTests" test
```

Os testes de Perfil não substituem a execução do teste de contexto com PostgreSQL (`DemoApplicationTests`). Use um banco separado para essa execução, conforme a seção Compilar e testar.

### Validação do conjunto

Os 11 testes de Perfil passaram na base após o PR #2. Depois, a combinação das contribuições de Perfil e Filme com as correções compartilhadas passou em 27 testes: os 11 de Perfil e 16 de segurança, validação, autenticação e OpenAPI. O contexto real de MVC/JWT/Swagger foi iniciado com os repositórios simulados, sem PostgreSQL; o agente Mockito foi carregado explicitamente neste ambiente.

Para executar o conjunto, integre os PRs de Perfil, Filme e correções compartilhadas. As correções usam springdoc 3.1.1 para Spring Boot 4, documentam todas as entidades, retornam 401 para token ausente/inválido e 400 para parâmetros malformados. O teste de contexto com PostgreSQL (`DemoApplicationTests`) continua sendo uma verificação separada.

## Frontend da Aplicação

O frontend é uma aplicação web (SPA) em HTML, CSS e JavaScript puro, servida pelo próprio Spring Boot. Não precisa de Node nem de um segundo servidor: com a API rodando (seção [Rodar no Windows](#rodar-no-windows)), basta abrir **http://localhost:8080**.

As telas foram projetadas antes no Figma, no arquivo **CarboFlix - Protótipo de Telas** (https://www.figma.com/design/KEuOFg8Cu1uI7ymmRFCwUZ). A página *Telas* tem as 10 telas e o fluxo principal navegável a partir do login (botão *Present*); a página *Componentes* tem os componentes e as variáveis de cor usados em todas elas. O CSS do frontend usa os mesmos tokens de cor e a mesma fonte (Inter) do protótipo.

| Tela (Figma) | Rota | O que faz na API |
| --- | --- | --- |
| 01 Login · 02 Cadastro | `#/login` | `POST /auth/login`, `POST /auth/register` |
| 03 Perfis · 04 Editar perfil | `#/perfis` | CRUD de `/perfis` e escolha do perfil ativo |
| 05 Catálogo | `#/catalogo` | `GET /filmes` e `/categorias`, com busca por título e filtro por categoria |
| 06 Detalhe do filme | `#/filmes/{id}` | `GET /filmes/{id}` e CRUD de `/avaliacoes` com o perfil ativo |
| 07 Gerenciar filmes · 08 Formulário de filme | `#/gerenciar` | CRUD de `/filmes`, com associação de categorias |
| 09 Categorias | `#/categorias` | CRUD de `/categorias` |
| 10 Minha conta | `#/conta` | `GET`, `PUT` e `DELETE /usuarios/{id}` |
| Recomendar filme | `#/recomendar` | `POST /recomendacoes` com o perfil ativo |

Depois do login, o token JWT fica no `localStorage` do navegador e vai no cabeçalho `Authorization: Bearer` de cada requisição. Se a API responder 401 (token expirado ou inválido), o frontend volta para o login. Os erros do `GlobalExceptionHandler` aparecem na interface: os de validação (400) embaixo de cada campo, e os de regra de negócio (404/409, como "Este perfil já avaliou este filme.") num alerta no formulário ou no diálogo.

No `SecurityConfig`, só o `GET` dos arquivos estáticos (`/`, `/index.html`, `/favicon.svg`, `/css/**`, `/js/**`) foi liberado. Todas as rotas de dados continuam exigindo o token.

### Estrutura

```
src/main/resources/static/
├── index.html            # página única; carrega js/main.js como módulo
├── favicon.svg
├── css/carboflix.css     # tokens de cor do Figma + estilos das telas
└── js/
    ├── main.js           # roteador (#/rota) e barra de navegação
    ├── api.js            # cliente da API (fetch + token + tratamento de erro)
    ├── session.js        # token, conta e perfil ativo no localStorage
    ├── ui.js             # componentes: pôster, avatar, estrelas, modal, toast, campos
    └── views/            # uma tela por arquivo
        ├── login.js  perfis.js  catalogo.js  filme.js
        ├── gerenciar-filmes.js  filme-form.js
        ├── categorias.js  conta.js
        └── recomendar.js     # formulário de recomendação com IA
```

Para quem for cadastrar filmes: se `posterUrl` for preenchido com uma URL `http(s)` de imagem, o pôster aparece no catálogo; sem URL (ou se a imagem não carregar), o frontend desenha um pôster com gradiente e o título, como no protótipo.

## Recomendação de filmes com IA (trabalho final)

O usuário responde um formulário de 5 perguntas e recebe 3 filmes do catálogo, cada um com uma justificativa curta gerada por IA. A abordagem é híbrida: **regras no backend filtram os candidatos e um LLM externo escolhe os 3 melhores e justifica cada um**. Não há modelo treinado nem hospedado no servidor; o LLM é chamado por API com o [LangChain4j](https://docs.langchain4j.dev/).

### Como funciona

1. `POST /recomendacoes` (com JWT) recebe as respostas e o `perfilId`. Perfil de outra conta → 404, como no CRUD de Perfil.
2. **Regras antes da IA** (`ClassificacaoIndicativa`): perfil `INFANTIL` só recebe L e 10; perfil `ADULTO` com companhia `FAMILIA` recebe L, 10 e 12; nos demais casos, todas. Depois sai todo filme acima da duração escolhida. A IA **nem recebe** os filmes barrados. Classificação fora do padrão (L, 10, 12, 14, 16, 18) é tratada como desconhecida e nunca é liberada quando há limite.
3. Os candidatos são ordenados: primeiro os das categorias pedidas, depois a maior média de avaliações.
4. O LLM recebe até 40 candidatos (título, sinopse, categorias, duração e média) e devolve JSON com 3 ids e justificativas. O backend **descarta qualquer id que não esteja entre os candidatos** e, se vierem menos de 3 válidos, completa pelo ranking.
5. **Fallback**: sem chave configurada, API fora do ar, timeout de 10 s, chave inválida, resposta sem JSON ou limite de uso atingido → a lista sai do ranking por regras e o campo `aviso` explica. O usuário nunca fica sem resposta.
6. Com menos de 3 candidatos, a IA não é chamada: a resposta é **200** com os filmes que existirem (0 a 2) e um `aviso`. O pedido era válido; só não há filmes suficientes, por isso não é um erro 4xx.
7. Cada recomendação fica registrada na tabela `recomendacao` (perfil, respostas, filmes devolvidos e `origem` `IA` ou `REGRAS`), para comparar depois o resultado da IA com o das regras.

O texto livre (`descricao`, até 300 caracteres) vai para o modelo como dado, entre as tags `<descricao_usuario>`, sem quebras de linha e sem `< > { }`. As instruções dizem ao modelo para nunca seguir ordens escritas ali, e as regras de classificação não dependem da IA.

### Requisição e resposta

```json
POST /recomendacoes
{
  "perfilId": 1,
  "categoriaIds": [3, 6],
  "duracaoMaxMin": 120,
  "companhia": "FAMILIA",
  "clima": "LEVE",
  "descricao": "Algo divertido com aventura, sem cenas pesadas"
}
```

| Campo | Valores |
| --- | --- |
| `categoriaIds` | Opcional. Prioriza (não exclui) filmes dessas categorias |
| `duracaoMaxMin` | Opcional. `90`, `120` ou `null` (sem limite) |
| `companhia` | `SOZINHO`, `CASAL`, `FAMILIA` (família com crianças) ou `AMIGOS` |
| `clima` | `LEVE`, `EMOCIONANTE`, `TENSO` ou `REFLEXIVO` |
| `descricao` | Opcional, até 300 caracteres |

```json
{
  "id": 12,
  "origem": "IA",
  "aviso": null,
  "recomendacoes": [
    { "filme": { "id": 4, "titulo": "Up: Altas Aventuras", "...": "mesmo FilmeResponse de /filmes" },
      "justificativa": "Aventura leve e divertida, boa para assistir em família." }
  ]
}
```

Códigos: 200 (inclusive com `aviso`), 400 (dados inválidos), 401 (sem token), 404 (perfil de outra conta ou categoria inexistente).

### Configurar a IA

A chave **nunca** vai para o front nem para o repositório: fica só em variável de ambiente. **Sem `LLM_API_KEY` a aplicação sobe normalmente** e a recomendação responde pelas regras.

| Variável | Padrão | Uso |
| --- | --- | --- |
| `LLM_PROVIDER` | `claude` | `claude` ou `openai`. O `openai` também atende APIs compatíveis (Gemini, Ollama...) com `LLM_BASE_URL` |
| `LLM_API_KEY` | (vazio) | Chave do provedor |
| `LLM_MODEL` | `claude-haiku-5-5` / `gpt-4o-mini` | Modelo usado |
| `LLM_BASE_URL` | (vazio) | Endereço alternativo da API (ex.: `http://localhost:11434/v1` no Ollama) |
| `LLM_TIMEOUT_SEGUNDOS` | `10` | Tempo máximo de espera pela IA |
| `RECOMENDACAO_LIMITE_IA_POR_HORA` | `20` | Recomendações com IA por conta por hora (`0` = sem limite). Passando disso, as regras respondem |

Localmente (PowerShell, na mesma janela em que roda a API):

```powershell
$env:LLM_PROVIDER = "claude"
$env:LLM_API_KEY = "<sua chave>"
.\mvnw.cmd spring-boot:run
```

No Render, a chave é preenchida em **Environment** do serviço (`LLM_API_KEY`). O `render.yaml` declara a variável com `sync: false`, então o valor não fica no Git e os syncs do Blueprint não o apagam.

Diferença em relação ao exemplo do professor: o projeto usa Spring Boot 4, e o `langchain4j-open-ai-spring-boot-starter` é feito para o Spring Boot 3. Por isso usamos os módulos `langchain4j`, `langchain4j-anthropic` e `langchain4j-open-ai` com uma classe `@Configuration` (`LlmConfig`), como a `OpenAiConfig` do exemplo. Os templates de prompt (`resources/prompts/*.st`) são lidos do classpath, e não de `src/main/resources` no disco, para funcionarem também dentro do `.jar` no Render.

### Estrutura

```
config/LlmConfig.java              # cria o cliente de IA conforme LLM_PROVIDER / LLM_API_KEY
ia/LlmClient.java                  # interface usada pelo serviço (troca de provedor sem mexer nele)
ia/LangChain4jLlmClient.java       # implementação sobre o ChatModel do LangChain4j
ia/RecomendacaoPrompt.java         # monta o prompt pelos templates e lê o JSON da resposta
service/RecomendacaoService.java   # regras, ranking, chamada à IA, validação, fallback e registro
service/ClassificacaoIndicativa.java
controller/RecomendacaoController.java  +  doc/RecomendacaoControllerDoc.java (Swagger)
entity/Recomendacao.java  +  enums Companhia, Clima, OrigemRecomendacao
resources/prompts/recomendacao-instrucoes.st  e  recomendacao-pedido.st
resources/db/migration/V8__criar_tabela_recomendacao.sql
```

### Filmes para demonstração

`scripts/carga-filmes.ps1` cadastra pela API as 11 categorias e os 44 filmes de `scripts/filmes-demo.json` (com classificações de L a 18 e durações variadas). Ele entra com uma conta já existente e só cria o que ainda não existe, então pode rodar mais de uma vez:

```powershell
# API local
.\scripts\carga-filmes.ps1 -Email seu@email.com
# API no Render
.\scripts\carga-filmes.ps1 -BaseUrl https://<servico>.onrender.com -Email seu@email.com
```

Se o PowerShell bloquear o script, rode antes `Set-ExecutionPolicy -Scope Process Bypass`. As classificações indicativas do arquivo são aproximadas, para demonstração.

### Testes

`RecomendacaoServiceTests` cobre os cenários do planejamento com a IA simulada (sem chave e sem rede): perfil infantil pedindo terror só recebe L ou 10, duração "até 90" nunca traz filme mais longo, a IA não recebe filmes barrados, id inventado ou repetido é descartado e a lista é completada, texto malicioso não quebra as regras, chave inválida/erro/resposta sem JSON caem no fallback, candidatos insuficientes avisam sem chamar a IA e o histórico é registrado. `RecomendacaoApiTests` testa o endpoint pelo MVC real (401, 404, 400, 200 e Swagger), e `ClassificacaoIndicativaTests` e `RecomendacaoPromptTests` testam as regras de classificação e a leitura da resposta do modelo.

## Deploy no Render

O projeto tem `Dockerfile` (o Render não tem runtime Java nativo) e um Blueprint em `render.yaml`, que cria o PostgreSQL 17 e o serviço web no plano gratuito, na região Virginia. Para publicar: no Render, **New > Blueprint**, escolha este repositório e confirme. O Render preenche sozinho `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` e gera um `JWT_SECRET`. O Flyway cria as tabelas no primeiro start.

Depois do deploy, o frontend fica na raiz da URL do serviço (`https://<servico>.onrender.com`) e o Swagger em `/swagger-ui.html`.

Limites do plano gratuito: o serviço hiberna após 15 minutos sem acesso e leva cerca de 1 minuto para voltar (abra o link um pouco antes de apresentar); o banco gratuito expira 30 dias após a criação e não tem backup.

Para a recomendação com IA, preencha `LLM_API_KEY` em **Environment** do serviço (veja [Configurar a IA](#configurar-a-ia)); sem ela o deploy funciona e a recomendação usa as regras.

Localmente nada muda: `DB_URL` continua tendo prioridade e a porta padrão continua 8080 (`server.port=${PORT:8080}`).

## Referências técnicas

- [Spring Initializr](https://start.spring.io/)
- [Spring Boot: Flyway e inicialização do banco](https://docs.spring.io/spring-boot/how-to/data-initialization.html)
- [Spring Boot: JPA e bancos SQL](https://docs.spring.io/spring-boot/reference/data/sql.html)
- [Flyway: migrations versionadas](https://documentation.red-gate.com/flyway/flyway-concepts/migrations/versioned-migrations)
- [Spring Security: autenticação com JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Spring Boot: validação de DTOs com Bean Validation](https://docs.spring.io/spring-boot/reference/io/validation.html)
- [Spring: tratamento de erro com `@ControllerAdvice`/`@ExceptionHandler`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-exceptionhandler.html)
- [springdoc-openapi: documentação do Swagger/OpenAPI no Spring Boot](https://springdoc.org/)
