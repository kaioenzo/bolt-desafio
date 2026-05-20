# Desafio Clientes

API REST para cadastro, manutenção, remoção lógica e consulta de clientes, implementada para o desafio técnico de Desenvolvedor(a) Java/Kotlin da Bolt.

O projeto atende ao enunciado do arquivo `desafio-dev-java-kotlin.pdf`: expõe operações REST para clientes, persiste os dados com JPA/Hibernate, consulta endereços no ViaCEP, impede remoção física, bloqueia unidades consumidoras nos estados não atendidos e publica um evento lógico para clientes com unidade consumidora em Minas Gerais.

## Stack

- Kotlin 2.3.21
- Java 21
- Spring Boot 4.0.3
- Maven
- Spring Web MVC
- Spring Data JPA / Hibernate
- H2 Database
- Spring Security
- Resilience4j
- springdoc OpenAPI / Swagger UI
- Docker e Docker Compose
- JUnit 5, MockMvc, Spring Security Test e ArchUnit

## Como Executar

Requisitos para execução local:

- JDK 21
- Maven instalado ou acesso à internet para o `./mvnw` baixar a versão configurada

Executar testes:

```bash
./mvnw test
```

Subir a aplicação localmente:

```bash
./mvnw spring-boot:run
```

Subir com Docker:

```bash
docker compose up --build
```

A aplicação sobe na porta exigida pelo desafio:

- API: `http://localhost:8082`
- Swagger UI: `http://localhost:8082/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8082/v3/api-docs`
- Health check: `http://localhost:8082/actuator/health`
- H2 Console: `http://localhost:8082/h2-console`

Credenciais do H2:

- JDBC URL: `jdbc:h2:mem:desafio`
- Usuário: `sa`
- Senha: vazia

## Autenticação

Spring Security foi incluído como diferencial do desafio. Os endpoints de clientes exigem autenticação por sessão server-side com cookie `JSESSIONID` `HttpOnly`.

Usuário inicial:

- E-mail: `admin@desafio.local`
- Senha: `admin123`

As credenciais podem ser sobrescritas por variáveis de ambiente:

- `APP_SECURITY_SEED_EMAIL`
- `APP_SECURITY_SEED_PASSWORD`
- `APP_SECURITY_SEED_ENABLED`

Fluxo de uso:

1. Fazer login em `POST /api/v1/auth/login`.
2. Reutilizar o cookie `JSESSIONID` nas chamadas autenticadas.
3. Encerrar a sessão em `POST /api/v1/auth/logout`.

Exemplo de login:

```bash
curl -i -c cookies.txt \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@desafio.local","password":"admin123"}' \
  http://localhost:8082/api/v1/auth/login
```

O CSRF está desabilitado porque a API foi modelada para consumo REST e para facilitar a avaliação via Swagger/Postman. Em produção, se houver uso direto por navegador com sessão por cookie, a decisão deve ser reavaliada conforme o tipo de cliente e a política de segurança do produto.

## Endpoints

Autenticação:

- `POST /api/v1/auth/login` - autentica o usuário e cria a sessão.
- `POST /api/v1/auth/logout` - encerra a sessão.
- `GET /api/v1/auth/me` - retorna o usuário autenticado.

Clientes:

- `POST /api/v1/customers` - cadastra cliente.
- `PUT /api/v1/customers/{id}` - atualiza cliente.
- `DELETE /api/v1/customers/{id}` - remove logicamente.
- `GET /api/v1/customers` - lista clientes ativos.
- `GET /api/v1/customers/{id}` - busca cliente ativo por ID.
- `GET /api/v1/customers/latest?limit=20` - lista os últimos clientes ativos em ordem decrescente de criação.

Exemplo de cadastro:

```bash
curl -i -b cookies.txt \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Maria Silva",
    "document": "12345678901",
    "address": {
      "zipCode": "30130-010",
      "number": "100",
      "complement": "Apto 301"
    },
    "consumerUnits": [
      {
        "name": "Minha casa",
        "installationNumber": "INST-0001",
        "address": {
          "zipCode": "30130-010",
          "number": "100"
        }
      }
    ]
  }' \
  http://localhost:8082/api/v1/customers
```

## Regras de Negócio

- O documento do cliente é único, inclusive para clientes removidos logicamente.
- Uma unidade consumidora não pode ser associada a clientes diferentes.
- O endereço do cliente e os endereços das unidades consumidoras são resolvidos via ViaCEP a partir do CEP informado.
- Clientes com unidade consumidora em `SP`, `RS` ou `PR` são rejeitados com `422 Unprocessable Entity`.
- Clientes com unidade consumidora em `MG` publicam, após o commit e com endereços verificados, um evento interno com o tópico lógico `analise_cliente_mg`.
- A remoção física não é utilizada; o endpoint de exclusão altera `active=false`.
- A listagem padrão retorna apenas clientes ativos.
- A listagem de últimos clientes limita o resultado entre 1 e 20 registros.
- As respostas de cliente expõem `addressVerified` e `addressVerificationProcessed`.

## ViaCEP e Resiliência

O ViaCEP foi isolado atrás da porta outbound `PostalCodeLookupPort`. Essa decisão evita que regras de aplicação dependam diretamente de HTTP, `RestClient` ou Resilience4j.

A implementação concreta fica em `ViaCepPostalCodeLookupAdapter` e usa:

- timeout HTTP configurável por `app.viacep.timeout-ms`;
- retry do Resilience4j com backoff exponencial e jitter;
- circuit breaker do Resilience4j;
- suspensão de transação durante chamadas HTTP externas com `@Transactional(propagation = NOT_SUPPORTED)`.

Comportamento atual:

- CEP inexistente no ViaCEP retorna `404 Not Found`.
- Falha de comunicação ou circuit breaker aberto durante o cadastro não bloqueia a criação do cliente.
- Quando o ViaCEP está indisponível, o cadastro é salvo com `addressVerified=false` e `addressVerificationProcessed=false`.
- `addressVerificationProcessed=false` indica que o cliente ainda será reprocessado pelo job.
- `addressVerificationProcessed=true` com `addressVerified=false` indica falha definitiva que exige intervenção manual.

## Verificação Assíncrona de Endereço

Para provar o conceito de DLQ sem adicionar Kafka, RabbitMQ ou uma tabela de jobs, a pendência fica persistida no próprio cliente. O scheduler `CustomerAddressVerificationScheduler` chama periodicamente o caso de uso de verificação pendente.

O job roda em um pool próprio de threads configurado por `SchedulingConfig`, com prefixo `address-verification-job-`. Essa separação evita que chamadas lentas ao ViaCEP ou lotes de reprocessamento consumam threads usadas pela aplicação para atender requisições HTTP.

Fluxo do job:

- busca clientes ativos com `addressVerified=false` e `addressVerificationProcessed=false`;
- tenta resolver novamente o endereço principal e os endereços das unidades consumidoras via ViaCEP;
- se todos os endereços forem válidos e nenhuma unidade estiver em `SP`, `RS` ou `PR`, atualiza os endereços resolvidos e marca `addressVerified=true`, `addressVerificationProcessed=true`;
- se algum CEP não existir ou uma unidade estiver em estado não atendido, publica `endereco_cliente_invalido_verificacao`, mantém `addressVerified=false` e marca `addressVerificationProcessed=true`;
- se o ViaCEP continuar indisponível, mantém `addressVerificationProcessed=false` para uma nova tentativa futura.

## Mensageria

O enunciado permite implementar o tópico `analise_cliente_mg` como evento interno da aplicação ou por mensageria externa. A escolha foi usar `ApplicationEvent` do Spring. O mesmo mecanismo é usado para o evento conceitual `endereco_cliente_invalido_verificacao`.

Justificativa:

- mantém o projeto simples e executável sem Kafka ou RabbitMQ;
- atende ao requisito de publicar o evento lógico;
- preserva portas outbound para trocar a implementação no futuro sem alterar os casos de uso.

O consumer do tópico não foi implementado porque o PDF informa que ele não é necessário.

## Arquitetura

A organização segue uma arquitetura hexagonal pragmática:

- `domain.model`: entidades JPA e regras de domínio.
- `domain.exception`: exceções de domínio.
- `application.port.inbound`: casos de uso, commands e views usados pelos adapters de entrada.
- `application.port.outbound`: contratos para persistência, ViaCEP e publicação de eventos.
- `application.service`: orquestração transacional e regras de aplicação.
- `adapter.inbound.web`: controllers REST, DTOs HTTP e tratamento de erros.
- `adapter.outbound.persistence`: repositories Spring Data e adapters JPA.
- `adapter.outbound.viacep`: integração HTTP com ViaCEP.
- `adapter.outbound.messaging`: publicação de eventos internos.
- `adapter.outbound.security`: integração do Spring Security com usuários persistidos.
- `config`: configurações de framework.

A decisão de manter as entidades de domínio como entidades JPA é pragmática para o tamanho do desafio. A separação completa entre modelo de domínio e modelo de persistência adicionaria mais código sem ganho proporcional aqui. Ainda assim, os services de aplicação dependem de portas, não de repositories Spring Data nem de adapters.

A direção de dependência é verificada por teste de arquitetura com ArchUnit.

## Justificativa das Escolhas Técnicas

- **Kotlin + Java 21**: Kotlin reduz boilerplate em DTOs, comandos e testes, enquanto Java 21 atende com folga ao requisito de Java 17+ do desafio.
- **Spring Boot 4.0.3**: simplifica configuração, injeção de dependência, web, validação, segurança, JPA e actuator.
- **Spring Web MVC**: suficiente para uma API REST tradicional com controllers síncronos e integração HTTP simples.
- **JPA/Hibernate**: atende diretamente ao requisito de persistência e permite modelar relacionamentos entre cliente e unidades consumidoras.
- **H2**: facilita avaliação local sem dependências externas de banco.
- **Spring Security**: diferencial do desafio; protege endpoints de clientes com autenticação por sessão e senha com BCrypt.
- **Resilience4j**: biblioteca consolidada para retry e circuit breaker, evitando implementação própria de resiliência.
- **springdoc OpenAPI**: gera documentação navegável dos endpoints em Swagger UI.
- **ApplicationEvent**: cumpre o requisito de tópico lógico sem exigir infraestrutura externa.
- **Docker Compose**: permite subir a aplicação na porta `8082` com um único comando.
- **ArchUnit**: protege a arquitetura hexagonal contra dependências invertidas.

## Configuração

As principais configurações ficam em `src/main/resources/application.yml`:

- `server.port`: porta HTTP, configurada como `8082`.
- `spring.datasource.*`: conexão H2 em memória.
- `spring.jpa.open-in-view=false`: evita sessão JPA aberta durante a renderização da resposta.
- `app.viacep.base-url`: URL base do ViaCEP.
- `app.viacep.timeout-ms`: timeout das chamadas HTTP.
- `app.address-verification.batch-size`: tamanho máximo do lote do job de verificação.
- `app.address-verification.scheduler-pool-size`: quantidade de threads dedicadas ao job de verificação.
- `app.address-verification.fixed-delay-ms`: intervalo entre execuções do job.
- `app.address-verification.initial-delay-ms`: atraso inicial do job após subir a aplicação.
- `app.security.seed-user.*`: usuário inicial.
- `resilience4j.retry.instances.viacep.*`: política de retry.
- `resilience4j.circuitbreaker.instances.viacep.*`: política de circuit breaker.

## Postman

A coleção do Postman está em:

```text
postman/desafio-clientes.postman_collection.json
```

Importe a coleção e execute contra `http://localhost:8082`. Execute primeiro a requisição de login para que o Postman mantenha o cookie de sessão nas chamadas seguintes.

## Testes

Executar:

```bash
./mvnw test
```

Cobertura implementada:

- testes de integração dos endpoints de clientes e autenticação com MockMvc;
- validação de regras de negócio principais;
- teste de configuração do Resilience4j;
- teste de arquitetura com ArchUnit para proteger a separação entre `domain`, `application` e `adapter`.

Para validar o pacote final:

```bash
./mvnw package
```

## Observações Para Avaliação

- A API foi mantida simples e executável localmente, conforme a expectativa do desafio.
- O banco é em memória; ao reiniciar a aplicação os dados são recriados.
- O H2 Console está habilitado para facilitar inspeção durante a avaliação.
- Logs foram adicionados em operações e falhas relevantes para rastreabilidade sem poluir o fluxo normal.
- A integração com ViaCEP não mantém transação aberta durante o request HTTP externo.
- A DLQ foi implementada de forma conceitual e simples no estado do cliente, suficiente para demonstrar reprocessamento e parada de retries em falhas definitivas.
- O job de verificação usa pool dedicado para limitar concorrência e proteger a aplicação contra exaustão de threads.
