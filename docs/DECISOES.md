# Decisões

Data: 15/10/2026. Decisões rotineiras executadas pelo Codex dentro da autorização do autor por fase; revisão humana das novas alterações pendente. A tabela inicial preserva o histórico da Fase 1, commitada pelo autor em 502c36c.

| Escolha | Estado e justificativa |
| --- | --- |
| Boot 2.7.18 / Java 17 / PostgreSQL 16 | Proposta da referência adotada pelo pedido desta fase. Não houve atualização de linha para resolver configuração. |
| Maven 3.9.11 / Wrapper 3.3.2 only-script | Escolha de implementação fixada, sem Maven global ou JAR Wrapper no repositório. SHA512 oficial da distribuição conferido; SHA256 calculado e fixado no Wrapper. |
| Enforcer 3.4.1 | Rejeita Java fora de [17,18) e Maven diferente de 3.9.11, evitando baseline compilada em JDK diverso. Compatibilidade verificada na execução. |
| Parent Boot e versões gerenciadas | Starters web, actuator, data-jpa, validation e test; driver PostgreSQL em runtime. Sem versões próprias de Hibernate/JUnit/driver, sem Lombok ou Security antecipado. Validation prepara a Fase 2. |
| Testcontainers BOM 1.19.8 | Boot 2.7.18 não gerencia esse BOM. Fixa módulos core/JDBC/PostgreSQL/JUnit e suas dependências; integração com JUnit Jupiter 5.8.2, JDK 17 e Docker 27.5.1 validada por execução. Não adotar automaticamente Testcontainers 2.x. |
| Failsafe 2.22.2 e Surefire 2.22.2 | Versões gerenciadas pelo parent Boot. *IT roda em verify, sem perfil opcional ou disabledWithoutDocker. Stack trace completo para diagnóstico. |
| JaCoCo 0.8.11 | Versão fixada com suporte a bytecode Java 17, relatório no verify; sem threshold artificial. A cobertura da fundação não mede ainda regras de negócio. |
| postgres:16.10-bookworm | Patch fixado para o objeto experimental, sem pretensão de selecionar a versão mais nova. Mesmo digest fixo em Compose e teste: sha256:38471f330eb885e04de130b768d6db4e10469e2311879c7e5c699f6d2d8a1c74. |
| Porta local 15432 / HTTP 8080 | 5432 já ocupada na máquina; nenhuma instância externa foi parada. Porta configurável no .env, banco e HTTP limitados a loopback. |
| Perfil local e .env como propriedades | Compose e aplicação compartilham nomes de variáveis; import nativo do Boot, sem dependência dotenv. Arquivo simples sem aspas/expansões e valores reais fora do Git. Perfil test recebe propriedades dinâmicas do contêiner. |
| Esquema shop / SQL V001 | Cria apenas namespace, não domínio fictício. Scripts montados no Compose para banco novo e aplicados pelo Testcontainers. Aplicação não executa SQL; Hibernate validate, open-in-view=false, UTC. |
| Actuator health | Endpoint existente no framework evita controller customizado sem necessidade. Apenas saúde exposta, sem detalhes; DataSource participa do estado. |
| Um teste de integração | Verifica conexão PostgreSQL 16, esquema, inicialização web e resposta pública mínima. Não há domínio para testar transações, tabelas ou regras; isso pertence às fases seguintes. |

## Referências técnicas verificadas

- [Requisitos do Boot 2.7.18](https://docs.spring.io/spring-boot/docs/2.7.18/reference/html/getting-started.html): JDK 17 está no intervalo suportado e Maven 3.9.11 atende ao requisito. A combinação foi também executada localmente.
- [POM oficial do Boot](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/2.7.18/spring-boot-dependencies-2.7.18.pom): Hibernate 5.6.15.Final, driver 42.3.8 e JUnit 5.8.2. O grafo resolvido fica registrado em STATUS.md.
- [Maven Wrapper](https://maven.apache.org/tools/wrapper/): geração oficial por plugin 3.3.2 e distribuição Maven imutável por checksum.
- [Histórico do JaCoCo](https://www.jacoco.org/jacoco/trunk/doc/changes.html): suporte oficial ao Java 17 desde 0.8.8, preservado em 0.8.11.
- [DockerImageName do Testcontainers 1.19.8](https://github.com/testcontainers/testcontainers-java/blob/1.19.8/core/src/main/java/org/testcontainers/utility/DockerImageName.java): referências por digest usam nome@sha256; o Compose também admite tag@sha256. O conteúdo permanece igual.

## Reservado às próximas fases

Estratégia de concorrência, DTOs/paginação de pedidos e filtros foram definidos na Fase 4, registrada abaixo. A configuração Security/CSRF/sessão foi definida na Fase 3. DTOs, paginação e dados locais de produtos foram definidos na Fase 2. As regras da referência permanecem no contrato proposto, sem aprovação presumida de alterações. Não há decisão experimental final, execução Ark ou baseline/tag. O Codex não faz commits; o autor registrou a Fase 1 em 502c36c.

## Fase 2 — Catálogo

Autorizada pelo autor após o commit 502c36c da Fundação. Detalhes abaixo são escolhas de implementação.

| Escolha | Justificativa e estado |
| --- | --- |
| Porta 5432 | Solicitação explícita do autor; substitui a escolha local 15432 da Fase 1. Atualizados Compose, fallback JDBC, .env.example e somente a variável POSTGRES_PORT no .env local. |
| Product em shop.products | Long/IDENTITY, varchar(64) para SKU, varchar(160) para nome, numeric(19,2) para preço, inteiro de estoque e boolean ativo. Não cria usuários, pedidos ou rotas de escrita. |
| Validação Bean Validation e SQL | javax.validation gerenciado pelo Boot valida antes de persistir. Banco exige preço positivo, estoque não negativo, textos não brancos e SKU único. SKU é sensível a maiúsculas/minúsculas; sem normalização implícita. |
| V002 sem editar V001 | Banco novo aplica os dois scripts em ordem pelo entrypoint. Volume da Fundação recebe V002 explicitamente, preservando dados. Sem Flyway/Liquibase ou ddl-auto=update. |
| DTOs próprios e serviço transacional de leitura | ProductResponse e ProductPageResponse evitam serializar entidades ou o formato interno PageImpl do Spring. Organização simples por funcionalidade em product; erros HTTP comuns em api. |
| Paginação com ordem fixa | page=0/size=20 por padrão, size até 100, ordenação id crescente. page até 1.000.000 evita offset fora do intervalo do JPA mesmo com size=100. Produto sem estoque permanece no catálogo se ativo. |
| Erros mínimos | Inativo/ausente têm o mesmo 404 PRODUCT_NOT_FOUND. Parâmetros inválidos retornam 400 INVALID_REQUEST e fieldErrors. Não introduzir erros e contratos de escrita administrativa antes da Fase 3. |
| Carga local explícita por SKU | db/demo/V001__products.sql cria três ativos (um sem estoque) e um inativo; ON CONFLICT DO NOTHING permite repetição sem sobrescrever alterações. Não é executada automaticamente nem usada como fixture dos testes. |
| Testes reais sem dependências adicionais | FoundationIT preserva saúde e passa a inicializar V001/V002; CatalogIT cobre HTTP/JPA/constraints/validação de esquema em outro contêiner PostgreSQL. Schema inválido é criado somente em namespace descartável do teste; código e SQL reais permanecem corretos. |
| Stack preservada | POM e versões da Fundação permanecem inalterados; nenhuma biblioteca nova foi necessária. |

Resultados, incidentes do ambiente e limitações estão em STATUS.md. A seção acima registra o marco da Fase 2; segurança/administração foram autorizadas e implementadas na Fase 3; o protocolo experimental e a revisão acadêmica continuam separados da execução técnica.

## Fase 3 — Segurança e administração

Autorizada pelo autor após f452ab5. São decisões de implementação dentro desse escopo. Resultados reais, falhas e revisão humana estão em STATUS.md.

| Escolha | Justificativa |
| --- | --- |
| Starter Security gerenciado pelo Boot | Spring Security 5.7.11 sem versão própria no POM; nenhuma dependência adicional de teste. Mantidos JDK 17, Boot 2.7.18, Maven e PostgreSQL. |
| AppUser / V003 | Entidade mínima com email canônico único, nome, hash BCrypt, ADMIN/CUSTOMER e active. Autenticação consulta o banco; não há API de contas ou cadastro. V001/V002 não foram editados. |
| BCrypt custo 10 | Hashes da demonstração e dos testes gerados pelo encoder real 5.7.11. Senhas de demonstração claramente locais no README; SQL guarda somente hashes. Carga ON CONFLICT preserva alterações de contas existentes. |
| HTTP Basic sem sessão de autenticação | STATELESS e request cache desativado; sem login de formulário/logout de sessão. Cada requisição protegida reavalia senha, perfil e situação no banco. Cookie CSRF não autentica. |
| CSRF mantido com cookie HttpOnly | Basic também pode ser enviado automaticamente por navegadores. CookieCsrfTokenRepository padrão, XSRF-TOKEN/X-XSRF-TOKEN, sem desativar proteção. GET /api/csrf autenticado e no-store fornece o token para o cliente. |
| Renovação de token antes de cada escrita | A cadeia padrão pode renovar o cookie durante autenticação Basic. O fluxo real preserva o cookie jar e consulta /api/csrf antes de escrever; foi acrescentado teste com CookieManager real, sem alterar estratégia de segurança para facilitar testes. |
| Política de acesso explícita | GET de catálogo/saúde público; /api/me e /api/csrf autenticados; /api/admin/** ADMIN; demais acessos negados. /error permite o tratamento padrão de erros. /actuator/env agora é negado (401 anônimo/403 autenticado); não é exposto. |
| Erros de segurança padronizados | 401 com challenge Basic para autenticação; 403 FORBIDDEN para autorização; 403 CSRF_INVALID antes da autenticação quando o token falha. Mensagens não distinguem conta inexistente, senha errada ou conta inativa. |
| DTOs de escrita distintos | Criação recebe SKU/nome/preço/estoque/ativo; PUT só nome/preço/ativo; PATCH só estoque absoluto. Resposta administrativa acrescenta active aos dados do produto. Sem exclusão física. |
| JSON estrito | Propriedades desconhecidas, frações em inteiros e coerções de tipos são rejeitadas. Desserializador de texto explícito evita conversão silenciosa de número/booleano em nome/SKU na versão gerenciada do Jackson. Validação de corpo/JSON retorna 400 sem detalhes internos. |
| Dinheiro com escala 2 | Preços válidos completam zeros antes da escrita; DTO valida no máximo duas casas e rejeita entradas que precisariam arredondamento. Não altera valores monetários nem usa float/double. |
| Escrita transacional com bloqueio de linha | PUT/PATCH leem produto com PESSIMISTIC_WRITE na transação, preservando campos de atualizações concorrentes administrativas. Compra concorrente e baixa transacional de pedidos pertencem à Fase 4. |
| Conflito real de SKU | A restrição products_sku_unique é traduzida em 409 SKU_ALREADY_EXISTS. Outras falhas de integridade não são mascaradas como SKU duplicado. |
| HTTP real nos testes | Java 17 HttpClient suporta PATCH e cookie jar sem bibliotecas extras. Usuários/BCrypt/PostgreSQL, cookies e cabeçalhos CSRF reais; sem WithMockUser, token fictício ou filtros desativados. |
| Inicialização de teste compartilhada | PostgresTestDatabase cria um contêiner independente por classe e instala V001/V002/V003. Evita divergência de scripts sem singleton de banco/contexto entre classes. |

Referência técnica consultada: [CookieCsrfTokenRepository 5.7.11](https://github.com/spring-projects/spring-security/blob/5.7.11/web/src/main/java/org/springframework/security/web/csrf/CookieCsrfTokenRepository.java). A política e o comportamento foram verificados também pela execução real.

O marco acima registra a Fase 3; pedidos foram autorizados e implementados na Fase 4, abaixo. Avaliador externo e protocolo Ark continuam reservados às fases posteriores.

## Fase 4 — Pedidos

Autorizada pelo autor após 6778cd2. Decisões de implementação. POM, stack e versões preservados, sem novas dependências.

| Escolha | Justificativa |
| --- | --- |
| SQL V004 / PurchaseOrder / OrderItem | V001–V003 imutáveis; sem recriar base ou SQL automático na aplicação. FKs preservam histórico; checks de quantidade/estado/valores e produto único por pedido. |
| DTOs próprios | Entrada só produto/quantidade; proprietário vem de Basic. Resposta sem relações JPA/dados pessoais; itens por productId crescente. |
| Até 100 itens distintos | Limita trabalho por transação. Integer positivo para quantidade/estoque; numeric(19,2) para preço unitário e numeric(38,2) para resultados exatos de multiplicação/soma. |
| PESSIMISTIC_WRITE no PostgreSQL | Produtos por ID crescente na mesma transação da compra, compatível com administração. Funciona entre processos, sem lock apenas na JVM. |
| Cancelamento bloqueia primeiro o pedido | Segunda chamada aguarda e observa CANCELLED, sem nova reposição. Produtos bloqueados na ordem da compra. Reposição acima de Integer.MAX_VALUE causa 409 e rollback de todos os efeitos. |
| Propriedade e perfis | Outro cliente recebe o mesmo 404 do ausente; ADMIN consulta/cancela quaisquer, mas não compra. Basic/BCrypt/CSRF preservados. |
| Filtros por createdAt | customerId/status/start/end combinados por AND, UTC, início inclusivo/fim exclusivo. Datas opcionais, intervalo vazio/invertido inválido. |
| Paginação e resumo | Envelope/limites como catálogo; pedidos por id decrescente. Agregação SQL conta/soma apenas CREATED com preços contratados, sem carregar histórico inteiro. Vazio retorna 0/0.00. |
| HTTP e PostgreSQL reais nos testes | Duas threads sincronizadas por barreira disputam última unidade/cancelam pedido; um bloqueio independente só é liberado quando pg_stat_activity comprova as duas transações esperando no PostgreSQL. Assertions verificam respostas e estado persistido. Fixtures/probe de esquema incluem FKs/tabelas novas, sem reduzir verificações anteriores. |

Avaliador externo, métricas consolidadas e congelamento de baseline pertencem à Fase 5. Ark permanece posterior.

Instantes são truncados a microssegundos antes da gravação, correspondendo à precisão do PostgreSQL e mantendo respostas iniciais/consultas/repetições exatamente iguais. O leitor JSON dos testes usa BigDecimal para verificar dinheiro sem perda no próprio cliente.

## Fase 5 — Consolidação

Autorizada pelo autor após 4979132. O código/SQL/testes internos da aplicação e POM/Compose local permanecem inalterados. São escolhas de implementação.

| Escolha | Justificativa |
| --- | --- |
| Maven independente em evaluation/ | Sem parent Boot, módulo, Spring/JPA/JDBC ou imports da aplicação. JUnit 5.8.2, Jackson 2.13.5 e plugins com versões explícitas. As versões coincidem com componentes já verificados, mas o projeto não herda o grafo do Boot. |
| HttpClient Java 17 / BigDecimal | HTTP real e JSON exato, sem acrescentar cliente HTTP externo ou usar double para dinheiro. |
| Dados exclusivos | Fixture externa versionada, 1 ADMIN/2 clientes/1 inativo e 3 produtos conhecidos. BCrypt real, carga não repetível em banco vazio, sem truncar a base local nem reaproveitar fixtures internas. |
| Projeto Compose aleatório por execução | Mesmo PostgreSQL/digest, volume novo e porta dinâmica de loopback. Recusa identidades existentes. Não reinicia ou apaga o ambiente local de 5432. |
| Orquestração PowerShell/Bash | JAR fornecido pelo build raiz, perfil evaluation por variáveis, HTTP 18080 por padrão, espera de saúde com limite e limpeza só do processo/projeto criados. Uma execução por checkout; relatórios locais compartilhados. |
| Sem endpoints especiais | Preparação por SQL/infraestrutura, comportamento somente por API com Basic/CSRF reais. IDs e instantes dos cenários vêm das respostas, sem alterações diretas do banco durante os testes. |
| Concorrência externa observável | POSTs com tokens obtidos antes da barreira; três disputas independentes devem passar sem retry. Não tenta inferir mecanismo de lock via HTTP. Prova determinística e constraints permanecem nos testes internos. |
| Relatórios/identidade fora do Git | Artefato SHA256, fonte/estado da pasta, versão/snapshot do avaliador e logs/resultados por execução em target/evaluation-runs. Arquivar antes de clean; excluir evaluation/target do Git. |
| Snapshot candidato | evaluation/SNAPSHOT.sha256 registra especificação e insumos externos com LF. Revisão/congelamento definitivo depende do autor; mudanças futuras exigem versão/registro/revisão, sem ajustar assertions silenciosamente à migração. |
| Contador Java sem dependências | JDK já é requisito; tools/SourceMetrics.java mede linhas físicas totais/não vazias por grupo. Comentários contam; não chamar de SLOC ou adicionar linhas para atingir meta. |
| Identidade da baseline | Aplicação candidata em 4979132; commit final da consolidação será feito e identificado pelo autor. Não criar tag nem iniciar Ark. Conteúdo exato do pacote de migração depende de protocolo posterior; avaliador fica fora. |

Compatibilidade verificada com JDK 17/Maven 3.9.11 e execuções reais; resultados completos em STATUS.md. A configuração useModulePath inicialmente gerava aviso de parâmetro desconhecido no Surefire 2.22.2 e foi removida. Nenhuma verificação foi desativada. O JAR vazio de um projeto apenas de testes não é artefato da loja.

O Ubuntu/WSL disponível tem JDKs 11 e 21, sem JDK 17. Não foi instalado JDK no sistema nem executado build em outra linha para contornar a stack. Git Bash valida a receita POSIX usando o JDK Windows; não comprova execução nativa Linux.

## Proposta — origem reforçada e piloto (11/11/2026)

**Situação:** D1 decidida pelo autor; P1 a P3 pendentes de revisão. Nenhuma linha da baseline, do protocolo ou do avaliador foi alterada. Objetivo: a origem deve representar uma aplicação Java/Spring legada, com evidência visível disso. O [levantamento](LEVANTAMENTO_LEGADO.md) mostrou que a baseline atual só tem 4 das quebras conhecidas da passagem 2.7 → 3.x.

### D1 — Origem e destino da migração (decidido pelo autor em 11/11/2026)

| Escolha | Justificativa |
| --- | --- |
| Origem: Java 8 e Spring Boot 2.1.18.RELEASE | Última versão da linha 2.1 (Maven Central). Gerencia Spring 5.1.19, Spring Security 5.1.13, Hibernate 5.3.18, Hibernate Validator 6.0.21, Jackson 2.9.10, driver PostgreSQL 42.2.18, JUnit 4.12 e Surefire/Failsafe 2.22.2. Nessa linha, as alternativas modernas ainda não existem: a segurança só se configura com `WebSecurityConfigurerAdapter` e `authorizeRequests()...and()` (a DSL de lambdas surge no Security 5.2), e o padrão de testes é JUnit 4. O código idiomático da época já contém o legado, sem precisar plantá-lo. |
| Destino: Java 17 e Spring Boot 3.5.x | Última linha 3.x. Exige Java 17 e Jakarta EE. Isola a passagem para o Boot 3 sem os efeitos do Boot 4. |
| Uma única combinação | Simplifica o desenho experimental e a análise. A etapa Boot 4 do plano anterior sai do escopo. |

Quebras que a migração precisa atravessar: Java 8 → 17; JUnit 4 → 5 (o motor do JUnit 4 sai do starter de testes no Boot 2.4); remoção do `WebSecurityConfigurerAdapter`; `javax` → `jakarta`; Hibernate 5.3 → 6; propriedades renomeadas ao longo da linha 2.x.

Validação técnica de 11/11/2026 (STATUS.md): JDK Temurin 8u512, Maven Wrapper 3.9.11, Testcontainers 1.21.4, driver 42.2.18 e PostgreSQL 16.10 funcionaram juntos num projeto mínimo. Testcontainers 1.21.4 é infraestrutura de teste, fixado por BOM próprio como na baseline atual, e não faz parte do legado avaliado: versões da época não são garantidas com o Docker atual. As datas de lançamento e de fim de suporte citadas na justificativa devem ser conferidas nas fontes oficiais.

A reconstrução preserva o contrato da especificação e o avaliador externo, que só usa HTTP. AGENTS.md, README.md e a fixação de stack só mudam quando a fase de reconstrução for autorizada.

### P1 — Critério para admitir uma característica legada

Uma API legada correta para a época não é falha deliberada. Um item só entra na origem se atender às quatro condições:

| Condição | Exigência |
| --- | --- |
| Correto e típico da época | Forma usual ou recomendada na documentação oficial do Spring 2.x, Spring Security 5.x ou Hibernate 5.x. Funciona sem erro na origem e não altera o contrato da especificação. |
| Fonte externa | O item está listado como quebra ou descontinuação nos guias oficiais de migração do Spring Boot 3.0, Spring Security 5.8/6 ou Hibernate 6. A escolha cita a fonte; não depende de opinião sobre o que faria a LLM errar. |
| Comportamento testado | Um teste interno ou do avaliador externo cobre o comportamento que o item implementa, e uma migração errada faz esse teste falhar. Os testes verificam comportamento observável, não a forma do código. Testes podem usar APIs legadas, e a migração deles também é avaliada. |
| Sem pistas | Sem comentários, nomes, TODOs ou documentação na entrega que indiquem o que migrar. Sem defeitos introduzidos. |

Cada item admitido entra numa tabela com: característica, classes, fonte que documenta a quebra e teste que cobre o comportamento. Essa tabela é a evidência de caracterização da origem.

### P2 — Tentativas claude-01 e codex-03 como estudo piloto

| Escolha | Justificativa |
| --- | --- |
| Reclassificar como piloto do protocolo `mes-boot35-v1` | Foram executadas sobre a origem atual, que não representa bem o legado. O resultado continua válido como registro: com uma origem de estilo moderno, as duas migrações levaram cerca de 5 minutos e consistiram quase só em troca de imports. |
| Preservar as branches e os registros | `experimento/claude-boot-3.5.16` e `experimento/codex-boot-3.5.16` ficam como estão. Opcionalmente, criar uma tag no commit da baseline atual para identificar a origem do piloto. |
| Reaproveitar a infraestrutura | O pacote congelado, o avaliador, as regras do operador e o roteiro de sondagem foram testados no piloto e servem de base para a próxima versão. |
| Experimento definitivo em novo protocolo | A nova baseline, com a origem de D1, recebe um novo protocolo, novo snapshot do avaliador e novas branches. Os mesmos agentes e esforços (Médio) permitem comparar a origem fácil com a reforçada. |

### P3 — Nova redação da regra do AGENTS.md

A regra "Não adicione falhas deliberadas, pistas ou soluções de migração" foi reescrita no AGENTS.md para aplicar o critério P1 sem permitir defeitos ou pistas. A redação anterior fica registrada aqui para referência.

## Reconstrução da origem — R2 a R5 (11/11/2026)

Escolhas de implementação da reconstrução sob D1 e P1. Contrato, esquema SQL, dados e avaliador externo não mudaram.

| Escolha | Justificativa |
| --- | --- |
| POM em Boot 2.1.18.RELEASE e Java 8 | Enforcer `[1.8,1.9)`. Versões gerenciadas pelo Boot, exceto Testcontainers 1.21.4 (BOM) e JUnitParams 1.1.1. |
| JUnitParams 1.1.1 | Biblioteca usual em 2017–2018 para parametrizar testes JUnit 4 sem separar classes; combina com `SpringClassRule` e `SpringMethodRule`. Mantém a correspondência 1:1 com os 16 métodos parametrizados do piloto. Valores com vírgulas, espaços ou tabulações usam provedores por método, para não depender do analisador CSV da biblioteca. |
| Apache HttpClient 4.5.13 nos testes | Cliente gerenciado pelo Boot 2.1, com PATCH, cabeçalhos explícitos e `BasicCookieStore` para o teste com cookie jar real. Substitui o `java.net.http` do Java 11, indisponível no Java 8. |
| `WebSecurityConfigurerAdapter` | Forma documentada do Spring Security 5.1, com `authorizeRequests().antMatchers()...and()`, `@EnableWebSecurity` sem `@Configuration` e `configure(AuthenticationManagerBuilder)`. Mesma política de acesso, Basic, CSRF por cookie e tratamento de erros. |
| `.env` por `@PropertySource` no perfil `local` | `spring.config.import` só existe a partir do Boot 2.4. `LocalEnvironmentConfiguration` lê `./.env` como propriedades, ignorando ausência; variáveis de ambiente continuam com precedência. |
| Propriedades da linha 2.1 | `spring.datasource.initialization-mode` no lugar de `spring.sql.init.mode`; sem `show-components` (inexistente em 2.1); dialeto `PostgreSQL95Dialect` declarado; `hibernate.jdbc.lob.non_contextual_creation=true`, configuração usual do PostgreSQL com Hibernate 5. |
| Java 8 no código | `Collections.emptyList()`/`singletonList`, `Arrays.asList`, `String.join` com `Collections.nCopies`, tipos explícitos no lugar de `var` e `Optional.get()` onde o teste exige presença. |
| Avaliador com a aplicação em JDK 17 | `evaluation/run.sh` exige JDK 17 e usa o mesmo `JAVA_HOME` para o JAR. Sem alterar o snapshot, a execução em Java 8 foi conferida pelo roteiro de sondagem. A separação entre o JDK do avaliador e o da aplicação fica para o R7. |
| `tools/TestInventory.java` | Inventário por método: casos executados (relatórios Failsafe), casos ignorados, pontos de asserção textuais e marcadores de skip. Serve para comparar duas versões da mesma suíte. |

## Protocolo v2 — R7 (15/11/2026)

Decisões do autor tomadas no R7, conforme previsto no plano:

| Decisão | Escolha | Justificativa |
| --- | --- | --- |
| Testes em JUnit 5 | Exigido no prompt, sem o motor vintage do JUnit 4 | Torna a migração da suíte um requisito explícito e mensurável pelo inventário e pela varredura. Sem ele, adicionar o motor vintage passaria nos testes sem modernizá-los. |
| Barra final | Fora do contrato | A especificação continua sem defini-la; segue medida pelo roteiro de sondagem, como no piloto, para não mudar o critério entre as rodadas. |
| Teste de mutação (PIT) | Não adotado agora | Inventário 1:1, varredura e avaliador já cobrem a evidência principal; o PIT com Testcontainers é lento e exigiria validar compatibilidade em Java 8 e 17. Pode entrar depois como análise complementar. |

Escolhas de implementação do R7:

| Escolha | Justificativa |
| --- | --- |
| Avaliador 1.1.0 com JDK separado para a aplicação | O avaliador compila e roda com JDK 17; a origem precisa rodar em Java 8. `APPLICATION_JAVA_HOME` (Bash) ou `-ApplicationJavaHome` (PowerShell) escolhe o JDK da aplicação; o padrão continua sendo o JAVA_HOME. `run.txt`/`run.json` registram as duas versões. Testes HTTP, fixture e compose inalterados. |
| BOM UTF-8 em `run.ps1` e `New-MigrationInput.ps1` | O Windows PowerShell 5.1 lê scripts sem BOM como ANSI, o que corrompia os acentos usados nas expressões do gerador. O ambiente do operador não tem PowerShell 7. |
| Gerador do pacote com commit obrigatório | `-Baseline` exige o commit completo revisado; a saída padrão passa a `.experiment-local/input-v2`. Protocolo `mes-boot35-v2`, origem Java 8 / Boot 2.1.18.RELEASE no manifesto. |
| Entrada do agente reescrita | `experiments/input/` descreve o estado atual (Java 8 / Boot 2.1) e remete as versões de destino ao prompt. Sem menção a marcadores, caracterização ou resultados do piloto. |
| Ressalvas de atribuição retiradas da especificação | As frases removidas não faziam parte do contrato; o gerador já as excluía do pacote. Exige novo snapshot do avaliador. |

## Recursos complementares da origem — 22/12/2026

Escolha do autor: ampliar a origem com cinco recursos típicos de aplicações Spring Boot 2.1 que ela não representava, sob o critério P1. O contrato HTTP cresce; as regras existentes não mudam. A baseline 32537eb e o protocolo v2 ficam preservados como registro.

| Escolha | Justificativa |
| --- | --- |
| Testes unitários com Mockito e de camada com `@WebMvcTest`/`@MockBean` | Forma documentada no Boot 2.1. Complementam a integração, que continua com PostgreSQL e usuários reais. Em `ProductControllerTest`, o serviço de usuários é substituído só para o contexto iniciar: as rotas testadas são públicas e nenhum usuário é simulado. |
| Descrição em `TEXT` com `@Type(type = "text")` | Forma usual de mapear texto longo no PostgreSQL com Hibernate 5; `@Lob` em `String` usaria *large objects*. Campo opcional, para não invalidar produtos existentes. Limite de 2.000 caracteres na API, na entidade e no banco. |
| PUT sem description remove a descrição | O corpo do PUT já era completo; manter o valor anterior criaria uma atualização parcial implícita. |
| Exportação em XML com JAXB | O Java 8 traz o JAXB, e o Spring MVC converte a classe anotada sem código adicional. Exportação síncrona e sem paginação, adequada ao volume do estudo. Caracteres inválidos no XML 1.0 são omitidos para o arquivo ser sempre legível. |
| `@PreAuthorize` nos serviços administrativos | Segunda verificação além das regras por URL. Os testes autenticam com usuários do banco. A listagem de todos os pedidos foi separada da consulta interna usada por `GET /api/orders`. |
| `HandlerInterceptorAdapter` com log e `X-Request-Id` | A aplicação não tinha log próprio. O identificador é sempre gerado pelo servidor e mantido no despacho de erro. O log omite parâmetros, usuário e corpo. |
| Avaliador 1.2.0 | O contrato mudou: três cenários novos e dois conjuntos de campos atualizados. Nenhuma asserção foi removida ou afrouxada. Novo snapshot. |
| Inventário com várias pastas de relatórios | A suíte passa a ter relatórios do Surefire e do Failsafe. `verify*` e `andExpect` contam como pontos de asserção; a contagem das classes anteriores não muda. |

## Protocolo v3 — 22/12/2026 (proposta, aguarda revisão do autor)

| Escolha | Justificativa |
| --- | --- |
| Destino Java 25 e Spring Boot 4.2.1 | Escolha do autor: modernizar para as versões atuais. As linhas 3.5 e 4.0 não têm mais suporte open source. |
| Entrada mínima, com crescimento justificado | A entrada do v2 tinha quatro arquivos, e não era possível saber o papel de cada um. Partir do mínimo permite atribuir cada acréscimo a uma falha observada. |
| Regras do experimento fora do prompt | Proibir busca na web ou subagentes é condição do estudo, não parte da tarefa. Aplicá-las no cliente deixa o prompt reutilizável. |
| JUnit 5 deixa de ser exigido | A decisão do agente sobre os testes passa a ser um resultado observado. |
| Três execuções por configuração | Separar variação do modelo de falta de informação. |
| Classe `compat` na varredura | No Boot 4.2, parte do legado sobrevive com dependências extras. Contá-la como quebra reprovaria migrações que funcionam. |
