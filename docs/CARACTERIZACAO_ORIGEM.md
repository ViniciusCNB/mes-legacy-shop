# Caracterização da origem — Java 8 / Spring Boot 2.1.18

Data: 11/11/2026; números e características M20–M25 atualizados em 22/12/2026. Etapa R6 do [plano](PLANO.md). Descreve as características legadas presentes na origem reconstruída, onde estão, por que a migração para Java 17 / Spring Boot 3.5 precisa tratá-las e qual teste falha se forem tratadas errado. O critério de admissão é o P1 de [DECISOES.md](DECISOES.md). O [levantamento anterior](LEVANTAMENTO_LEGADO.md) descreve a baseline do piloto.

## Resumo

| | Piloto (Java 17 / Boot 2.7.18) | Origem (Java 8 / Boot 2.1.18) |
| --- | --- | --- |
| Tipos de marcador legado presentes | 3 | 25 (19 de quebra, 6 de obsolescência) |
| Ocorrências | 96 | 219 |
| Destinos do piloto (claude-01, codex-03) | 0 | — |
| Código de produção (arquivos / linhas físicas) | 42 / 1.565 | 46 / 1.786 |
| Testes internos (arquivos / linhas físicas) | 5 / 1.126 | 10 / 2.166 |
| Testes internos (métodos / casos / pontos de asserção) | 39 / 123 / 230 | 76 / 176 / 395 |

A baseline do protocolo v2 (32537eb) tem a suíte anterior ao reforço de 22/12/2026: 39 métodos, 123 casos e 230 pontos de asserção, em 1.303 linhas físicas, e não tem as características M20–M25. O contrato também mudou depois dela: descrição do produto, exportação em XML e identificação de requisições.

Contagens geradas por `java tools/LegacyScan.java <raiz>` e `java tools/SourceMetrics.java` (JDK 17); inventário da suíte por `tools/TestInventory.java`. Na origem, o legado aparece no código de produção, na configuração, no build e na suíte de testes.

## Características legadas

**Quebra:** com o marcador presente, a aplicação não compila, não inicia ou não passa nos testes no Boot 3.5. **Obsoleto:** ainda funciona no Boot 3.5, mas está descontinuado ou foi substituído pelo idioma da stack de destino; a modernização é medida pela varredura.

A coluna "Verificado" indica como a quebra foi confirmada nos artefatos do Boot 3.5.16 (Hibernate 6.6.x, Spring Security 6.5.x, Spring Framework 6.2.x) baixados no repositório Maven local.

| ID | Característica | Onde | Tipo | Efeito no Boot 3.5 | Verificado | Teste que detecta migração errada | Fonte oficial |
| --- | --- | --- | --- | --- | --- | --- | --- |
| M01 | `javax.persistence`, `javax.validation`, `javax.servlet` | 18 arquivos de produção (entidades, repositórios, DTOs, controladores, `OrderService`, tratadores de erro, interceptador), `CatalogIT` e `RequestLoggingInterceptorTest` | Quebra | Jakarta EE 9+: os pacotes passam a ser `jakarta.*` | Compilação no piloto | Toda a suíte (não compila) | Boot 3.0 Migration Guide |
| M02 | `extends WebSecurityConfigurerAdapter` | `SecurityConfiguration` | Quebra | Classe removida no Security 6 | Ausente do `spring-security-config` 6.5 | Toda a suíte (não compila) | Blog Spring Security, fev/2022; Security 6.0 migration |
| M03 | `antMatchers(...)` | `SecurityConfiguration` (8 regras) | Quebra | Removido; passa a ser `requestMatchers` | `AbstractRequestMatcherRegistry` 6.5 só tem `requestMatchers` | Toda a suíte (não compila) | Security 6.0 migration |
| M04 | `authorizeRequests()` | `SecurityConfiguration` | Obsoleto | Descontinuado em favor de `authorizeHttpRequests` | Ainda presente no 6.5 | Varredura | Security 6.0 migration |
| M05 | Encadeamento `.and()` da DSL | `SecurityConfiguration` | Obsoleto | Descontinuado em favor da DSL de lambdas | Ainda presente no 6.5 | Varredura | Security 6.1 release notes |
| M06 | `@EnableWebSecurity` sem `@Configuration` | `SecurityConfiguration` | Quebra | A anotação deixa de incluir `@Configuration`; a configuração é ignorada e vale a segurança padrão do Boot | Meta-anotação presente no 5.1.13 e ausente no 6.5 | `SecurityAdminIT`, `OrdersIT` e avaliador (401/403, CSRF e erros JSON) | Security 6.0 migration |
| M07 | `CookieCsrfTokenRepository` sem tratador de requisição | `SecurityConfiguration`, `CsrfController` | Quebra | Token mascarado (XOR) e carregamento adiado; o token publicado deixa de ser igual ao cookie | Piloto: as duas tentativas precisaram ajustar | `csrf(...)` em `SecurityAdminIT` e `OrdersIT`; avaliador | Security 5.8/6.0 migration (exploits) |
| M08 | Dialeto `PostgreSQL95Dialect` declarado | `application.yml` | Quebra | Dialetos versionados saem do `hibernate-core` 6; o contexto não inicia | Classe ausente do `hibernate-core` 6.6.53 | Toda a suíte e avaliador (contexto não inicia) | Hibernate 6.0 migration guide |
| M09 | `spring.datasource.initialization-mode` | `application.yml` | Obsoleto | Propriedade com descontinuação de nível `error` desde 2.5; substituída por `spring.sql.init.mode` e ignorada no 3.5 | Metadados do `spring-boot-autoconfigure` 3.5.16 | Varredura (o valor `never` coincide com o efeito padrão para PostgreSQL) | Boot 2.5 release notes |
| M10 | Java 8 (`java.version` 1.8, enforcer `[1.8,1.9)`) | `pom.xml` | Quebra | Boot 3 exige Java 17 | Requisito do Boot 3 | Build (enforcer e compilação) | Boot 3.0 Migration Guide |
| M11 | Parent `2.1.18.RELEASE` | `pom.xml` | Quebra | É o objeto da migração | — | — | — |
| M12 | JUnit 4 (`org.junit.Test`, `@Rule`, `@ClassRule`, `@After`, `@RunWith`) | 8 classes de teste | Quebra | O starter de testes traz só a JUnit Platform; testes JUnit 4 não executam sem o motor vintage. Com `failIfNoTests=true`, o Failsafe falha | Comportamento do Boot desde 2.4 | Build (`failIfNoTests`) e inventário | Boot 2.4 release notes; guia de migração do JUnit 5 |
| M13 | `SpringRunner`, `SpringClassRule`, `SpringMethodRule` | 5 classes de teste | Quebra | Integração JUnit 4 do Spring TestContext | Idem M12 | Idem M12 | Idem M12 |
| M14 | JUnitParams (`JUnitParamsRunner`, `@Parameters`) | `pom.xml` e 4 classes de teste | Quebra | Sem suporte à JUnit Platform; passa a ser `@ParameterizedTest` | Idem M12 | Idem M12; inventário confere os 176 casos | Guia de migração do JUnit 5 |
| M15 | Contêiner Testcontainers como `@ClassRule` | 4 classes de teste | Obsoleto | Substituído por `@Testcontainers`/`@Container` (JUnit 5) ou `@ServiceConnection` | Testcontainers 1.21.4 ainda tem regras JUnit 4 | Varredura | Documentação do Testcontainers |
| M16 | `ConfigFileApplicationContextInitializer` | `CatalogIT` | Quebra | Removido; passa a ser `ConfigDataApplicationContextInitializer` | Classe ausente do `spring-boot-test` 3.5.16 | `CatalogIT` (não compila) | Boot 2.4 release notes; Boot 3.0 Migration Guide |
| M17 | `org.springframework.boot.web.server.LocalServerPort` | `SecurityAdminIT`, `OrdersIT` | Quebra | Removido do pacote antigo; existe só em `org.springframework.boot.test.web.server` | Classe só no novo pacote no 3.5.16 | Não compila | Boot 2.7 release notes; Boot 3.0 Migration Guide |
| M18 | Apache HttpClient 4 (`org.apache.http`) | `pom.xml`, `HttpResult`, `SecurityAdminIT`, `OrdersIT` | Quebra | O Boot 3.5 não gerencia mais a versão do HttpClient 4; só o HttpClient 5 | `spring-boot-dependencies` 3.5.16 sem `httpclient.version` | Build (dependência sem versão) | Boot 3.0 Migration Guide |
| M19 | `ApplicationContextInitializer` com `TestPropertyValues` para o banco | 4 classes de teste | Obsoleto | Substituído por `@DynamicPropertySource` (Boot 2.2.6+) ou `@ServiceConnection` (3.1+) | Ainda funciona no 3.5 | Varredura | Documentação do Spring Boot |
| M20 | `@MockBean` | `ProductControllerTest` | Obsoleto | Descontinuado desde o Boot 3.4 em favor de `@MockitoBean`; **removido no Boot 4.0** | Presente no `spring-boot-test` 3.5.16, com `@Deprecated(since = "3.4.0")` | Varredura; no Boot 4, `ProductControllerTest` não compila | Boot 4.0 Migration Guide |
| M21 | `@Type(type = "text")` do Hibernate | `Product` | Quebra | O tipo deixa de ser indicado por nome; `@Type` recebe uma classe `UserType` | Atributo `type` ausente no `hibernate-core` 6.6.53 | Toda a suíte (não compila); `CatalogIT.persistsAndPublishesDescriptionsAsText` se o texto for mapeado como `@Lob` | Hibernate 6.0 migration guide |
| M22 | JAXB em `javax.xml.bind` | `CatalogExport` | Quebra | O JAXB saiu do JDK no Java 11, e o pacote passa a ser `jakarta.xml.bind` | Módulo ausente no JDK 17 | `SecurityAdminIT.exportsTheWholeCatalogAsXml` e avaliador | JEP 320; Boot 3.0 Migration Guide |
| M23 | `@EnableGlobalMethodSecurity(prePostEnabled = true)` | `SecurityConfiguration`; `@PreAuthorize` em `ProductAdminService` e `OrderService` | Obsoleto | Descontinuado em favor de `@EnableMethodSecurity` | Ainda presente no `spring-security-config` 6.5.11 | Varredura; `SecurityAdminIT.protectsAdministrativeServicesBeyondTheRoutes` se a proteção for perdida | Security 5.8/6.0 migration |
| M24 | `extends HandlerInterceptorAdapter` | `RequestLoggingInterceptor` | Quebra | Classe removida; implementa-se `HandlerInterceptor` | Classe ausente do `spring-webmvc` 6.2.8 | Toda a suíte (não compila); `CatalogIT.identifiesEveryResponseHandledByTheApi`, `RequestLoggingInterceptorTest` e avaliador | Javadoc do Spring Framework 5.3 |
| M25 | `OutputCapture` como `@Rule` | `RequestLoggingInterceptorTest` | Quebra | Pacote `org.springframework.boot.test.rule` removido; passa a ser `OutputCaptureExtension` | Classe ausente do `spring-boot-test` 3.5.16 | `RequestLoggingInterceptorTest` (não compila) | Boot 2.2 release notes |

As fontes oficiais citadas devem ser conferidas antes de entrar no texto da dissertação. A coluna "Verificado" foi conferida nos JARs; as referências bibliográficas ainda não foram revisadas.

M20–M25 entraram em 22/12/2026, com recursos novos da aplicação e da suíte. O efeito descrito é o do Boot 3.5, como nas demais linhas. Para o Boot 4, muda a classificação de M20; as outras precisam ser reavaliadas quando o destino do protocolo for alterado.

## Mudanças de comportamento sem marcador textual

| Comportamento | Situação na origem | Cobertura |
| --- | --- | --- |
| Barra final nas rotas (Spring MVC 6 deixa de casar `/rota/`) | 7 rotas aceitam barra final, igual à baseline do piloto | `OrdersIT` e `SecurityAdminIT` (as 7 rotas) e roteiro de sondagem. Fora da especificação e do avaliador |
| Mapeamento de `Instant` no Hibernate 6 (`TIMESTAMP_UTC`) | `created_at`/`cancelled_at` em `timestamptz`, `hibernate.jdbc.time_zone=UTC` | `OrdersIT` (filtros nos limites exatos de tempo) e avaliador |
| Formato do token CSRF e renovação do cookie | Token igual ao cookie; renovado após escrita autenticada | Testes de CSRF e roteiro de sondagem |

## Como a evidência é usada

1. **Antes da migração:** esta tabela e a varredura mostram o legado na origem.
2. **Depois da migração:** a varredura no destino mostra o que foi removido e o que restou; o inventário mostra que os 76 métodos e 176 casos foram preservados, sem skips e sem perda de asserções; o avaliador externo e o roteiro de sondagem mostram o comportamento.
3. **Leitura conjunta:** uma migração que só adiciona o motor vintage do JUnit 4 passa nos testes, mas mantém M12 a M14 na varredura. Uma que remove testes ou asserções passa na varredura, mas aparece no inventário.
