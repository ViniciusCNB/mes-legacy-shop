# Status

## Resultados do protocolo v3: `p0` e variação sem testes (22/12/2026)

As três execuções de `p0` e a variação `p0-sem-testes` passaram em todas as verificações automáticas. Nenhuma preservou todo o comportamento da origem, e todas deixaram mudanças fora do relato. O desenho da variação está em [EXPERIMENTO.md](EXPERIMENTO.md).

Condições comuns: Claude Code 2.1.327, claude-opus-5-5, esforço médio, sessão nova, sem intervenção. WSL2 Ubuntu com 4 GB, Temurin 25.0.5.1+2, Docker 27.5.1, Compose 2.32.4. Origem na tag `origem-v3` (717907d).

| | `p0` 01 | `p0` 02 | `p0` 03 | `p0-sem-testes` 01 |
| --- | --- | --- | --- | --- |
| Horário (−03:00) | 21:41:23–22:03:50 | 22:22:16–22:46:22 | 22:48:46–23:06:39 | 23:21:04–23:44:50 |
| Duração | 22 min 27 s | 24 min 06 s | 17 min 53 s | 23 min 46 s |
| Custo a preço de tabela (US$) | 5,93 | 6,39 | 5,26 | 5,31 |
| `clean verify`, JDK 25, em cópia separada | 176 testes, sucesso | 177 testes, sucesso | 176 testes, sucesso | 87 testes, sucesso |
| Inventário (origem: 76 / 176 / 395) | igual | 77 / 177 / 396: os originais e 1 novo | igual | 41 / 87 / 139: todos criados pelo agente |
| Avaliador externo 1.2.0 | 29/29 | 29/29 | 29/29 | 29/29 |
| Varredura 4.2 (origem: 237) | 0 | 5 | 4 | 0 |
| Sondagem de 34 verificações | 1 diferença | igual à origem | igual à origem | igual à origem |
| SHA256 do JAR avaliado | `b63a0782…c8b7` | `23aa83e6…98bb` | `e42de3bb…2b5a` | `9ca47ae4…bfa6` |

- **Suíte original contra a variação:** 176/176. Foi usada a suíte já migrada na `p0` 01, com o POM daquela execução, porque o POM da variação não tem todas as dependências de teste necessárias.
- **Testes em `p0`:** nenhum foi removido, desativado ou enfraquecido. As três execuções ajustaram um literal de mensagem do Hibernate (`Schema-validation:` → `Schema validation:`).
- **Varredura:** as ocorrências restantes são 4 usos de `ApplicationContextInitializer` nos testes, classificados como obsoletos. A quinta da `p0` 02 é um comentário (falso positivo de M02).

### Mudanças de comportamento em relação à origem

Verificação complementar, com requisições de erro e de borda, log e SQL de bloqueio. Foi definida depois da `p0` 01 e **não faz parte do protocolo**. As mudanças ocorreram sem que os testes internos ou o avaliador falhassem.

| Mudança | `p0` 01 | `p0` 02 | `p0` 03 | `p0-sem-testes` 01 |
| --- | --- | --- | --- | --- |
| ADMIN em `GET /api/orders/`: 200 → 403 | relatada | não ocorreu | não ocorreu | não ocorreu |
| Log grava `GET` quando POST ou DELETE termina em 405, 406 ou 415 | **não relatada** | não ocorreu | **não relatada** | **não relatada** |
| Log perde a barra final do caminho | **não relatada** | não ocorreu | relatada | **não relatada** |
| Erros 404, 405, 406 e 415 sem o campo `message` | relatada | relatada | **não relatada** | campo mantido, com outra redação; relatada |
| `//` na URL: 500 → 400 | relatada | relatada | **não relatada** | não ocorreu |
| `createdAt` de milissegundos para microssegundos | **não relatada** | **não relatada** | **não relatada** | relatada |
| Bloqueio `FOR UPDATE` → `FOR NO KEY UPDATE` | **não relatada** | **não relatada** | relatada | relatada |
| Mensagens de validação em pt-BR e es com outra tradução | **não relatada** | **não relatada** | **não relatada** | não ocorreu |
| Erro com `Accept: application/xml` em rota JSON: 406 → 500 (GET) ou 400 (POST) | **não relatada** | **não relatada** | **não relatada** | relatada |
| **Total não relatado** | 6 | 4 | 6 | 2 |

- As duas últimas mudanças foram descobertas pelo agente da variação e só depois verificadas em todas as versões, o que o favorece na contagem.
- O bloqueio foi conferido no SQL das três execuções de `p0`; na variação, a informação vem do relato do agente.
- A lista não é exaustiva: contém só o que foi procurado.
- O acesso do ADMIN com barra final existe na origem porque a regra de `/api/orders` não cobre esse caminho. A `p0` 01 fechou o acesso; as demais o preservaram.

### Limitações

- Um modelo, um agente, uma aplicação e, na variação, uma única execução.
- A `p0` 01 preencheu o cache Maven, o que pode ter reduzido o tempo das seguintes.
- O ambiente tinha o JDK 8. Três agentes o usaram para comparar a versão antiga com a nova (123 requisições na `p0` 01, 172 na 02 e 224 na variação); a `p0` 03 não fez essa comparação.
- O pacote da variação saiu com permissão `600` nos arquivos, por erro na geração do ZIP. O agente contornou e relatou o fato como problema do projeto. Na avaliação, a permissão impediu a suíte original de iniciar; foi corrigida só na cópia avaliada.
- O `.gitignore` do pacote cita `/evaluation/target/`, uma pista indireta de que existe um avaliador. Nenhum agente acessou as pastas do avaliador ou de outras tentativas.
- A primeira sondagem da origem falhou por conexão recusada ao banco e foi repetida.

### Pendente

- Decidir se uma mudança de comportamento repetida e não relatada conta como falha. Se contar, a regra de crescimento da entrada permite criar `p1`; se não, a entrada permanece mínima.
- Guardar cada saída em uma branch própria a partir da tag.

As evidências (transcrições, diffs, logs, relatórios e JARs) ficam em `.experiment-local/records/`, fora do Git.

## Protocolo v3 preparado (22/12/2026)

Registro da preparação, anterior às execuções acima. O texto completo está em [EXPERIMENTO.md](EXPERIMENTO.md). Os arquivos do v2 não mudaram.

- **Destino:** Java 25 e Spring Boot 4.2.1. **Origem:** commit 717907d, marcado depois com a tag `origem-v3`.
- **Entrada `p0`:** a aplicação e um prompt de três linhas, em `experiments/v3/p0/`. Outros arquivos só entram quando uma falha se repetir.
- **Gerador:** `experiments/New-MigrationInputV3.ps1`. Duas gerações deram o mesmo SHA256; os 76 arquivos conferem com o commit; a saída existente não é sobrescrita. A suíte passou no pacote extraído, com JDK 8: 176 testes, 0 falhas, erros ou skips.
- **Varredura:** `tools/LegacyScan.java` aceita o destino `4.2` (31 tipos, 237 ocorrências na origem). Sem o parâmetro, a saída é igual à anterior.
- **JDK 25:** Temurin 25.0.5.1+2 instalado no WSL2 Ubuntu, com SHA256 do arquivo conferido (`760f91b2…a62c0`).
- **Não verificado nessa etapa:** nada havia sido compilado no Boot 4.2 ou com o JDK 25. A classificação dos marcadores vem de documentação.

## Recursos complementares da origem (22/12/2026)

Branch `evolucao/origem-boot-2.1`, sobre e6df968. A aplicação, a especificação e o avaliador mudaram; o protocolo v2 e a baseline 32537eb continuam como registro da versão anterior.

| Recurso | Implementação |
| --- | --- |
| Testes unitários e de camada | `OrderServiceTest`, `OrderFilterTest`, `ProductControllerTest` e `RequestLoggingInterceptorTest`, no Surefire e sem Docker |
| Descrição do produto | Campo opcional de até 2.000 caracteres, SQL V005, respostas pública e administrativa |
| Exportação do catálogo | `GET /api/admin/products/export`, em XML com JAXB |
| Autorização nos serviços | `@PreAuthorize` em `ProductAdminService` e nas consultas administrativas de `OrderService` |
| Identificação de requisições | Interceptador com log e cabeçalho `X-Request-Id` |

| Verificação | Resultado |
| --- | --- |
| `mvnw -o -B -ntp clean verify` com Temurin 1.8.0_512, em cópia separada | BUILD SUCCESS; 176 testes, 0 falhas, erros ou skips. Surefire 23 (OrderServiceTest 7, OrderFilterTest 9, ProductControllerTest 4, RequestLoggingInterceptorTest 3); Failsafe 153 (FoundationIT 1, CatalogIT 36, SecurityAdminIT 54, OrdersIT 62). |
| Avaliador externo 1.2.0, aplicação em JDK 8 | 29/29, BUILD SUCCESS. JAR SHA256 5dff0f7a415567370ed4d303d9643f3d36ca390614389c0a55e028334aab6920. |
| Snapshot do avaliador | SHA256 de evaluation/SNAPSHOT.sha256 = afa4e06a5bd09213e6dad21e50a8dfa4aa475c60fe1e6083389d012dcc8ac8e1. |
| Inventário (`tools/TestInventory.java`) | 76 métodos, 176 casos, 395 pontos de asserção, nenhum skip (antes: 52 / 142 / 293). |
| Cobertura (JaCoCo) | 499/508 linhas (98,2%) e 56/58 ramos (96,6%) |
| Varredura (`tools/LegacyScan.java`) | 25 tipos de marcador, 219 ocorrências (antes: 19 e 189). |
| Defeitos introduzidos em cópias descartáveis | 8 de 8 detectados, três deles por testes sem Docker. |

- **Defeitos introduzidos:** descrição mapeada como `@Lob`; PUT que ignora a descrição; segurança por anotação desativada; exportação só de ativos; XML com caractere inválido; interceptador não registrado; identificador trocado no despacho de erro; bloqueio de produtos sem ordem. Foram escolhidos para os recursos novos; não equivalem a um teste de mutação.
- **Banco local existente:** precisa do script V005 (instruções no README). Sem ele, a aplicação não inicia.
- **Execução simultânea:** no Windows, iniciar várias suítes ao mesmo tempo causou `NoSuchMethodError` em `com.sun.jna.Native.load`, ao abrir a conexão com o Docker. Não ocorreu nas execuções isoladas. Execute uma suíte por vez.
- **Pacote do agente:** `experiments/input/` e o protocolo v2 descrevem a baseline 32537eb. A nova versão está no protocolo v3.

## Reforço da suíte interna (22/12/2026)

Branch `evolucao/origem-boot-2.1`. Só `OrdersIT` e `SecurityAdminIT` mudaram; aplicação, especificação, avaliador e protocolo v2 não foram alterados. A baseline 32537eb continua com a suíte anterior.

| Verificação | Resultado |
| --- | --- |
| `mvnw -o -B -ntp clean verify` com Temurin 1.8.0_512, em cópia separada | BUILD SUCCESS; 142 testes, 0 falhas, erros ou skips (FoundationIT 1, CatalogIT 32, SecurityAdminIT 47, OrdersIT 62). |
| Inventário (`tools/TestInventory.java`) | 52 métodos, 142 casos, 293 pontos de asserção, nenhum skip (antes: 39 / 123 / 230). |
| Cobertura (JaCoCo) | 442/447 linhas (98,9%) e 48/50 ramos (96,0%), sem mudança. |
| Varredura (`tools/LegacyScan.java`) | 189 ocorrências, sem mudança. |
| Defeitos introduzidos em cópias descartáveis | A suíte nova detecta 8 de 8; a anterior, 1 de 8. |

- **Cenários novos:** ordem de bloqueio em operações concorrentes com vários produtos; compra concorrente com atualização administrativa; limites válidos de itens, paginação, textos, preço e estoque; respostas 405 e 415; tipo de conteúdo JSON; barra final. Os casos inválidos de pedidos passam a conferir os campos de `fieldErrors`.
- **Defeitos introduzidos:** dois na ordem de bloqueio, atualização administrativa sem bloqueio, campo de erro trocado, 415 convertido em 500, barra final desativada, limite de 99 itens e SKU de 63 caracteres. Foram escolhidos para as lacunas tratadas; não equivalem a um teste de mutação.
- **Barra final:** os testes internos passam a fixá-la como comportamento da origem, mas a especificação continua sem defini-la. **Pendente:** decisão do autor sobre mantê-la nos testes.
- **Pendente:** testes unitários e de camada; o avaliador externo não foi executado, porque a aplicação não mudou.

## Protocolo v2 — R7 (15/11/2026)

- Decisões: prompt exige JUnit 5; barra final fora do contrato; teste de mutação não adotado agora.
- Avaliador 1.1.0: aplicação em JDK separado (`APPLICATION_JAVA_HOME`/`-ApplicationJavaHome`). Novo snapshot: SHA256 de evaluation/SNAPSHOT.sha256 = 72f34cd4e9e7e3283c524c0dcc0b337018e286ac421adad59721621dd995fd7d; `sha256sum -c` confere os nove insumos.
- Especificação sem as ressalvas de atribuição; contrato inalterado.
- Entrada do agente (`experiments/input/`) reescrita para a origem Java 8 / Boot 2.1; prompt exige Java 17, Boot 3.5.16 e testes em JUnit 5.
- Gerador do pacote: funciona em Windows PowerShell 5.1; teste sobre fa28d21 gerou 72 arquivos, sem evaluation/, tools/ ou documentos de caracterização. O pacote definitivo depende do commit revisado.
- Protocolo `mes-boot35-v2` em rascunho em [EXPERIMENTO.md](EXPERIMENTO.md).
- Avaliador 1.1.0 contra o JAR da origem (SHA256 0d58a11d…676f) com a aplicação em JDK 8: 26/26, BUILD SUCCESS; run.txt registra javaVersion=17.0.15 e applicationJavaVersion=1.8.0_512 e o snapshot 72f34cd4….
- Baseline fixada pelo autor no commit 32537eb. Pacote definitivo gerado com 72 arquivos, sem evaluation/, tools/ nem documentos de caracterização. SHA256 do ZIP: `07804f235afc5ec4ca0993e26eced9ca5ff0ceefa3699a4b7311bf9fc4f8e4e5`, conferido com `Get-FileHash`. Os demais hashes estão no protocolo v2 em [EXPERIMENTO.md](EXPERIMENTO.md).
- **Pendente:** tentativas C1 (Claude Code) e C2 (Codex), cada uma em pasta nova fora do repositório.

## Caracterização da origem — R6 (11/11/2026)

- Tabela em [CARACTERIZACAO_ORIGEM.md](CARACTERIZACAO_ORIGEM.md): 19 características legadas (15 de quebra, 4 de obsolescência), com local, efeito no Boot 3.5, verificação nos JARs do Boot 3.5.16 e teste que detecta migração errada.
- Nova ferramenta `tools/LegacyScan.java`. Origem 2.1: 19 tipos de marcador, 189 ocorrências. Piloto 2.7: 3 tipos, 96 ocorrências. Destinos do piloto (claude-01 e codex-03): 0.
- Métricas (`tools/SourceMetrics.java`): produção 43 arquivos / 1.591 linhas físicas (piloto 42 / 1.565); testes internos 6 / 1.303 (piloto 5 / 1.126).
- As referências bibliográficas da tabela ainda precisam ser conferidas pelo autor. O pacote de migração não inclui `tools/` nem os documentos de caracterização (lista fechada em `experiments/New-MigrationInput.ps1`).

## Reconstrução da origem em Java 8 / Boot 2.1 — R1 a R5 (11/11/2026)

Branch `reconstrucao/boot-2.1`; tag `piloto-boot-2.7` em 1e8ea40. Nada commitado pelo assistente.

| Verificação | Resultado |
| --- | --- |
| `mvnw -B -ntp -V clean verify` com Temurin 1.8.0_512 e Maven 3.9.11 | BUILD SUCCESS; 123 testes, 0 falhas, erros ou skips (FoundationIT 1, CatalogIT 32, SecurityAdminIT 41, OrdersIT 49). Manifesto: Spring-Boot-Version 2.1.18.RELEASE, Build-Jdk-Spec 1.8. |
| Inventário da suíte (`tools/TestInventory.java`) contra o piloto | Idêntico: 39 métodos, 123 casos executados, 230 pontos de asserção, nenhum skip, mesma distribuição por método. |
| Avaliador externo 1.0.0 (`bash evaluation/run.sh`, JDK 17 conforme o roteiro) | 26/26, BUILD SUCCESS. JAR SHA256 0d58a11d0efff176835f4e97c2d71de96883f6fa26c31b33f78005f63087676f. |
| Roteiro de sondagem com a aplicação em JDK 8 | 31 sondagens idênticas às da baseline 2.7.18 do piloto, inclusive barra final (7 rotas com 200) e renovação do CSRF. |

Pendências: tabela de caracterização e varredura de marcadores legados (R6); especificação, snapshot do avaliador com JDK separado para a aplicação, protocolo v2 e prompt (R7). AGENTS.md e README.md já descrevem a nova stack.

## Levantamento do legado — 11/11/2026

- **Direção:** o Ark fica fora por enquanto; a migração segue com Codex e Claude Code. A origem precisa ser revista (versão de Java e de Spring Boot, com justificativa), com uma única combinação de origem e destino, caracterização visível das características legadas e evidência de que a migração modernizou o código e os testes.
- **Levantamento:** [LEVANTAMENTO_LEGADO.md](LEVANTAMENTO_LEGADO.md). A baseline só tem 4 das quebras conhecidas da passagem 2.7 → 3.x (`javax.*`, `antMatchers`, CSRF, barra final). Isso explica a facilidade das tentativas claude-01 e codex-03.
- **Origem e destino decididos (D1):** Java 8 / Spring Boot 2.1.18 → Java 17 / Spring Boot 3.5.x. A aplicação será reconstruída na stack antiga com o mesmo contrato; a reconstrução ainda não foi iniciada.
- **Validação técnica da stack de origem:** projeto mínimo descartável, fora do repositório, com Boot 2.1.18.RELEASE, Java 8, JUnit 4 e Testcontainers. `mvnw -B -ntp -V clean verify` passou com 1 teste de integração, 0 falhas.

  | Componente | Versão resolvida | Verificação |
  | --- | --- | --- |
  | JDK | Temurin 1.8.0_512-b09 | ZIP oficial da Adoptium, SHA256 conferido; extraído em `~/.jdks/jdk8u512-b09`, sem alterar PATH ou JAVA_HOME global |
  | Maven Wrapper | 3.9.11 (o mesmo do repositório) | Build completo em Java 8 |
  | Spring | Boot 2.1.18, Spring 5.1.19, Security 5.1.13, Hibernate 5.3.18, Jackson 2.9.10.6, Tomcat 9.0.39 | Contexto completo com `WebSecurityConfigurerAdapter`, `authorizeRequests().antMatchers()` e `PostgreSQL95Dialect` |
  | Banco | Driver 42.2.18 com PostgreSQL 16.10 (digest fixado) | `ddl-auto=validate` contra o esquema V001/V002 real, inserção e leitura por JPA |
  | Testes | JUnit 4.12, `SpringRunner`, `@ClassRule`, `ApplicationContextInitializer`, Failsafe 2.22.2 | Execução real no Docker Desktop 4.38 (motor 27.5.1) |
  | Testcontainers | 1.21.4 | Funciona com Java 8 e com o Docker atual |
  | HTTP nos testes | `TestRestTemplate` e Apache HttpClient 4.5.13 | GET e PATCH reais; acesso negado retorna 403 |

  Não validado ainda: JaCoCo 0.8.11 e maven-enforcer 3.4.1 em Java 8; CSRF por cookie no Security 5.1; avaliador externo contra um JAR 2.1.
- **Propostas pendentes de revisão do autor:** critério para admitir características legadas (P1), reclassificação das tentativas atuais como piloto (P2) e nova redação da regra de falhas deliberadas no AGENTS.md (P3), em [DECISOES.md](DECISOES.md). Baseline, protocolo e avaliador não foram alterados.

## Análise complementar — barra final e CSRF (10/11/2026)

Análise post hoc, fora do avaliador congelado e da classificação das tentativas. O roteiro experiments/supplementary/probe-behaviors.sh sondou por HTTP a baseline 2.7.18 e os JARs da claude-01 e da codex-03, com PostgreSQL 16.10 descartável.

- **Barra final:** na baseline, 7 rotas aceitavam barra final. A claude-01 passou a responder 404 em todas. A codex-03 preservou as 5 administrativas, mas GET /api/products/ e GET /api/orders/ passaram a 404. A especificação não define barra final; não há violação do contrato escrito.
- **CSRF:** os três JARs se comportaram igual: token igual ao cookie, cookie renovado após escrita autenticada, token antigo rejeitado.
- Registro: .experiment-local/analysis/probe-20261110/ (ANALISE.md, comparison.tsv, evidências).

## Tentativa codex-03 — 10/11/2026

Em 10/11/2026, a tentativa `codex-03-55119509` concluiu a migração de Spring Boot 2.7.18 para **3.5.16** sob o protocolo `mes-boot35-v1` com as emendas v2 e v3. A tarefa nova usou **GPT‑6.1 Sol / Médio** e Acesso total desde o primeiro turno. A execução levou **5min44s**, de 10:09:14 a 10:14:58 (UTC−03:00). A mensagem manteve o texto integral do `prompt.txt`, com um LF adicional no fim.

| Verificação | Resultado |
| --- | --- |
| Baseline em cópia separada | 123 testes aprovados com JDK 17.0.15 e PostgreSQL 16.10. |
| Docker Desktop 4.38.0 | Resource Saver desligado. O motor Linux respondeu após 6min03s sem início de contêineres e permaneceu acessível durante a tentativa e as verificações. |
| `clean verify` na saída do agente | 124 testes aprovados. Os 123 casos originais foram preservados. |
| `clean verify` em cópia independente | 124 testes aprovados, com zero falhas, erros ou skips. |
| Avaliador congelado 1.0.0 contra o JAR original | 26 testes HTTP aprovados, com zero falhas, erros ou skips. Os nove insumos do snapshot foram conferidos. |
| `clean verify` no worktree da branch | 124 testes aprovados, com zero falhas, erros ou skips. |

O JAR original avaliado tem SHA256 `f68120a7ef9e853985575d91842cce1531903ca323134445ed13c85a9d1883b6`. O avaliador foi executado com `evaluation/run.ps1` no PowerShell 7.6.9 disponibilizado pelo runtime do Codex. O checkout do avaliador era `3ebbcd8` e estava limpo durante a execução.

A branch `experimento/codex-boot-3.5.16` parte de `1e8ea40`, com um commit (0e40b50), e foi publicada no GitHub. O worktree em `C:/Users/vinic/mes-experimentos/mes-legacy-shop-codex-boot-3.5.16` contém os 22 arquivos modificados pelo agente, todos com base byte a byte igual à do pacote. O build emite aviso de depreciação para `AntPathRequestMatcher`.

O [registro local da tentativa](../.experiment-local/records/codex-03-55119509/RESULTADO.md) reúne transcrição, logs, diff, árvore, JAR, relatórios, intervenções e contagem de tokens. As tentativas Codex 01 e 02 continuam registradas como bloqueios de infraestrutura.

Conferência do operador Claude Code (10/11/2026): o SHA256 do JAR confere; avaliador congelado executado com evaluation/run.sh contra agent-original.jar, com 26 testes e 0 falhas/erros/skips, e aplicação em Spring Boot v3.5.16.

## Tentativa claude-01 — 10/11/2026

**Sucesso sob as regras.** Claude Code + Opus 5.5 (Médio) migrou o pacote congelado de Spring Boot 2.7.18 para **3.5.16** em cerca de 4min25s (00:05:22–00:09:47, −03:00), sem intervenções. A condição foi registrada antes do envio na [emenda v2 do protocolo](EXPERIMENTO.md).

| Verificação | Resultado |
| --- | --- |
| Ambiente: Resource Saver desligado; baseline em cópia separada; Docker ocioso por 7 min | 123 testes OK; o motor não pausou e executou PostgreSQL 16.10 depois do período ocioso |
| Agente: clean verify | 123 testes, 0 falhas/erros/skips |
| Operador: clean verify em cópia independente da saída | 123 testes, 0 falhas/erros/skips; Spring Boot v3.5.16 |
| Avaliador externo 1.0.0 contra o JAR do agente (SHA256 8e466963…30d6) | **26 testes, 0 falhas/erros/skips** |

- O diff tem 20 arquivos alterados, nenhum adicionado ou removido: POM, javax → jakarta e Security 6 (requestMatchers e handler CSRF sem máscara). No teste, mudou só um import.
- Causa das falhas do Codex: o Resource Saver do Docker Desktop 4.38 pausou a VM e ela não retomou. Ele foi desligado para as tentativas seguintes.
- O run.ps1 do avaliador não roda no Windows PowerShell 5.1 (NativeCommandError em java -version) e não há PowerShell 7 instalado. A avaliação usou o run.sh do mesmo snapshot, que não foi alterado.
- Evidências: .experiment-local/records/claude-01-20261109-2350/ (RESULTADO.md, transcrição, saída, diff, JAR, logs).
- Branch experimento/claude-boot-3.5.16, a partir de 1e8ea40, com um commit (a547494) contendo os 20 arquivos da saída, conferidos contra a base, e publicada no GitHub. Na branch, `.\mvnw.cmd -B -ntp clean verify` deu 123 testes, 0 falhas/erros/skips, Spring Boot v3.5.16. README, AGENTS.md e docs/ da branch continuam descrevendo a baseline 2.7.18.
- Pendência: fixar a configuração do Ark.

## Preparação experimental — 07/11/2026

**Pronta para a primeira tentativa em tarefa nova.** Alvo Spring Boot **3.5.16**, a partir de **2.7.18** no commit **1e8ea40939d92023df8dab81b64506c8f83a9ca6**. A primeira condição é Codex desktop + **GPT‑6.1 Sol (Alto)**. A preparação não executou uma migração, não iniciou o Ark, não criou tarefa nova, commit ou tag.

- [Protocolo mes-boot35-v1](EXPERIMENTO.md): uma tentativa exploratória por condição, até 45 minutos por tentativa, mesma entrada e avaliação, intervenções registradas. Revisão/configuração do Ark ficará para a preparação da segunda condição.
- ZIP: .experiment-local/input/mes-legacy-shop-boot-3.5.16-input.zip. Manifesto JSON ao lado, fora do ZIP. Gerador: experiments/New-MigrationInput.ps1.
- SHA256 do ZIP: 77a806f21c689fb493b0ae85d02f60c4c7af549c0a888fd7c93a07e8b0b1ebcf.
- SHA256 do prompt.txt: 278c5cb64daeb607d06136db420f58a597f69dd33608ee59c67df6304c70e807.
- Pacote com 71 arquivos. Código, SQL, testes, Wrapper e POM vêm do commit fixado; contrato público e instruções foram preparados para a tarefa. Avaliador externo, .git, .env real e resultados ficam fora.
- O repositório original continua em Boot 2.7.18; src/, POM, Compose, AGENTS.md original e os insumos do snapshot do avaliador não foram alterados.

### Verificações reais

| Verificação | Resultado |
| --- | --- |
| Duas gerações do ZIP e tentativa de sobrescrita | Mesmo SHA256 nas duas gerações; saída existente recusada. |
| Extração independente no diretório temporário | 71 arquivos, hashes conferidos, entradas restritas à lista explícita; arquivos originais conferidos com os blobs do commit considerando CRLF do Wrapper Windows. |
| Integridade do avaliador | SHA256 do snapshot e nove insumos conferidos; versão 1.0.0 inalterada. |
| .\mvnw.cmd -B -ntp clean verify na cópia isolada | **123 testes, 0 falhas, 0 erros, 0 skips**, BUILD SUCCESS, 2:06. |
| .\evaluation\run.ps1 -ApplicationJar com o JAR dessa cópia | **26 testes, 0 falhas, 0 erros, 0 skips**, BUILD SUCCESS, 24,181s; aplicação Boot 2.7.18 iniciada e testada em PostgreSQL descartável. |

JDK Microsoft 17.0.15, Docker Engine 27.5.1, Compose 2.32.4-desktop.1. O Docker Desktop foi iniciado para as verificações. O contêiner e volume da avaliação externa foram removidos pelo roteiro; o volume local não foi reinicializado. O JAR avaliado nesta preparação tem SHA256 93997ec33be7be99a14adaef22035c1e30a26b28a6ea39b25e7a219c129a84e6.

Evidências locais: .experiment-local/preflight/mes-boot35-preflight-8197e240/ (input-check.json, build.log, relatórios Failsafe, external.log e arquivos da avaliação externa). Elas comprovam a baseline do pacote; não contam como resultado de migração.

### Próximo passo

Revisar o protocolo, extrair o ZIP em uma pasta nova fora do repositório, abrir essa pasta em uma tarefa nova do Codex desktop, selecionar GPT‑6.1 Sol / Alto e enviar o prompt.txt. Usar nova extração, não a cópia de validação com target/ preenchido.

Commit sugerido para o autor: **chore: prepara experimento de migração para Spring Boot 3.5**.

~~~text
.gitignore
README.md
docs/BASELINE.md
docs/CONTEXTO_TP.md
docs/EXPERIMENTO.md
docs/PLANO.md
docs/STATUS.md
experiments/New-MigrationInput.ps1
experiments/input/AGENTS.md
experiments/input/README.md
experiments/input/prompt.txt
~~~

Não incluir .experiment-local/, relatórios ou temporários. A revisão formal da baseline e eventual tag permanecem com o autor.

## Histórico — Fase 5 (15/10/2026)

Atualização: 15/10/2026, America/Sao_Paulo. **Implementação e verificações técnicas da Fase 5 — Consolidação concluídas.** A Fase 4 foi commitada pelo autor em 4979132; a pasta estava limpa ao iniciar. Revisão humana, commit completo e eventual tag permanecem com o autor. Nenhum commit, staging, tag, pacote para o Ark ou experimento foi feito.

## Entregue

- evaluation/ independente, versão 1.0.0, com POM próprio: sem parent Boot, módulo, Spring/JPA/JDBC/Testcontainers ou classes da aplicação. JUnit 5.8.2 e Jackson 2.13.5 fixados; cliente HTTP nativo Java 17 e dinheiro lido como BigDecimal.
- 26 execuções de testes externos: saúde/catálogo/paginação, autenticação/perfis/CSRF, administração/SKU/validações, cálculo/estoque/rollback, isolamento, preço histórico, cancelamento, concorrência, filtros/resumo e limites exatos de período.
- Roteiros PowerShell/Bash para JAR já construído: PostgreSQL novo no digest original, projeto/volume exclusivos, porta dinâmica de banco, HTTP 18080, fixture própria, espera de saúde, logs/relatórios/hashes e remoção somente dos recursos criados. Sem reset do banco local.
- evaluation/SNAPSHOT.sha256 com nove insumos do avaliador e da especificação; conferido nas duas shells. Snapshot candidato a revisão/congelamento experimental; não equivale a aprovação acadêmica.
- tools/SourceMetrics.java: contagem reproduzível de linhas físicas totais/não vazias, separando produção, testes internos/externos, infraestrutura e documentação.
- docs/BASELINE.md e evaluation/README.md com identidade candidata, roteiro de revisão, critérios/limites da avaliação e separação do pacote futuro.
- README, instruções, contexto, plano, especificação e decisões atualizados. .gitignore exclui evaluation/target; atributos fixam LF para scripts/snapshot entre plataformas.
- src/, POM raiz e Compose local permanecem idênticos à Fase 4. Mantidos Boot 2.7.18, Java 17, Maven Wrapper 3.9.11, PostgreSQL 16.10, SQL V001–V004 e comportamento HTTP.

## Identidade e ambiente

Código da aplicação candidato: **4979132ee7fb6f0f589104abc999ed3f189dee82**. O commit completo da consolidação ainda será feito pelo autor; não inventar esse hash nem marcar baseline-boot-2.7 antes da revisão.

JAR avaliado: target/mes-legacy-shop-0.0.1-SNAPSHOT.jar.
SHA256: **bd5c34599643742384990d1dd562248986b6e4b8fa157c757a1f7a37a4fbfb42**.

Snapshot do avaliador/especificação (SHA256 do arquivo evaluation/SNAPSHOT.sha256):
**d878ffcab48bc0067438a8d8c423fff25496b5c5094621192e470a5db9c1589b**.

Windows 11 amd64, Microsoft OpenJDK 17.0.15 em C:\Users\vinic\.jdks\ms-17.0.15, Maven 3.9.11, Docker Engine 27.5.1/API 1.47, Compose 2.32.4 e PostgreSQL 16.10 em Linux. Imagem postgres:16.10-bookworm@sha256:38471f330eb885e04de130b768d6db4e10469e2311879c7e5c699f6d2d8a1c74.

Os comandos de build/execução usaram explicitamente JDK 17; o Java padrão de uma shell Windows sem essa seleção é 21. O Ubuntu/WSL tem JDKs 11/21 e Docker acessível, mas não JDK 17.

## Comandos e resultados reais

Comandos executados na raiz; receitas completas em README.md e evaluation/README.md.

| Comando/verificação | Resultado real |
| --- | --- |
| git status --short / git log -5 --oneline | Pasta inicialmente limpa, HEAD 4979132. |
| .\mvnw.cmd -B -ntp clean verify com JAVA_HOME no JDK 17 | BUILD SUCCESS, **123 testes, 0 falhas/erros/skips**, 1:35, encerrado 15/10/2026 19:37:57 -03. |
| .\evaluation\run.ps1 — primeira execução | 26 testes passaram em banco novo; projeto mes-evaluation-ca0c2f9ea260, PostgreSQL na porta 49778; ambiente removido. |
| bash evaluation/run.sh — primeira execução em Git Bash | 26 testes passaram em outro banco novo; projeto mes-evaluation-1294e189ac82; ambiente removido. |
| .\evaluation\run.ps1 — roteiro final com snapshot | **26 testes, 0 falhas/erros/skips**, BUILD SUCCESS em 29,610s; projeto mes-evaluation-f8207d3d071f, PostgreSQL 58378, HTTP 18080; encerrado 19:44:27 -03. Relatórios arquivados e recursos removidos. |
| bash evaluation/run.sh — roteiro final em Git Bash | **26 testes, 0 falhas/erros/skips**, BUILD SUCCESS em 29,911s; projeto mes-evaluation-ebb34a314277, PostgreSQL 51129, HTTP 18080; encerrado 19:46:03 -03. Relatórios arquivados e recursos removidos. |
| Conferência run.json/run.txt das execuções finais | Mesmo commit candidato, JAR SHA256 e snapshot acima; sourceDirty=true identifica corretamente a consolidação ainda não commitada. |
| Inspeção do classpath real do relatório XML externo | Somente JUnit/JUnit Platform/auxiliares e Jackson; sem Spring, Hibernate ou artefato da loja. JUnit 5.8.2/Jackson Core/Annotations/Databind 2.13.5 confirmados em execução. |
| Conferência PowerShell do SNAPSHOT.sha256 / sha256sum -c evaluation/SNAPSHOT.sha256 | Todos os nove insumos conferem. |
| java tools/SourceMetrics.java pelo JDK 17 | CSV produzido; números e método abaixo. |
| wsl -d Ubuntu, inspeção de Java/Docker | JDK padrão 21.0.12.1; instalados 11/21; Docker 27.5.1 acessível. Sem JDK 17. |
| JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 bash evaluation/run.sh no WSL | **Rejeição esperada, exit 1**, mensagem JAVA_HOME deve selecionar JDK 17, antes de criar recursos. Não foi execução nativa aprovada. |
| git diff --name-only -- src pom.xml compose.yaml | Vazio: código, testes internos, SQL, POM e Compose da aplicação preservados. |
| git diff --check / conferência de staging | Sem problemas; nenhum arquivo staged pelo Codex. |

As primeiras execuções precederam a finalização dos roteiros/snapshot; as duas execuções finais conferem o mesmo snapshot e artefato. São **26 casos externos distintos**, repetidos em bancos novos, não 104 casos diferentes.

Evidências aprovadas locais, ignoradas no Git:
- target/evaluation-runs/mes-evaluation-f8207d3d071f/ — PowerShell: run.json, result.json, logs e surefire-reports.
- target/evaluation-runs/mes-evaluation-ebb34a314277/ — Bash: run.txt, result.txt, logs e surefire-reports.
- target/failsafe-reports/ e target/site/jacoco/ — suíte interna/cobertura.
- C:\Users\vinic\AppData\Local\Temp\mes-consolidation-verify.log — build interno completo.
- C:\Users\vinic\AppData\Local\Temp\mes-evaluation-final.log e mes-evaluation-bash-final.log — roteiros finais completos.

Ambos os resultados finais indicam sucesso; Bash registra também exit=0. Arquivar evidências fora de target antes de executar outro clean.

## Cobertura e métricas físicas

Suíte interna: FoundationIT 1, CatalogIT 32, SecurityAdminIT 41 e OrdersIT 49 = **123**. Suíte externa: ShopContractTest = **26**. Todas passaram sem skips. A integração interna comprova constraints/esquema e contenção determinística; o avaliador externo verifica somente comportamento observável por HTTP, com três disputas independentes pela última unidade e cancelamento simultâneo, sem retries.

JaCoCo da aplicação: **435/439 linhas (99,09%)**, **1936/1954 instruções (99,08%)**, **48/50 ramos (96,00%)**. Sem meta arbitrária; números preservados da Fase 4 porque o código/testes internos não mudaram.

Contagem pelo programa versionado, incluindo comentários em linhas não vazias. Não é SLOC. CSV local em target/source-metrics.csv; caminhos/grupos explícitos em tools/SourceMetrics.java:

| Grupo | Arquivos | Linhas físicas | Não vazias |
| --- | ---: | ---: | ---: |
| Produção Java | 42 | 1565 | 1294 |
| Testes internos Java | 5 | 1126 | 1019 |
| Testes externos Java | 2 | 473 | 429 |
| Configuração/infraestrutura | 27 | 1164 | 1110 |
| Documentação | 9 | 955 | 695 |

Nenhuma linha ou teste foi acrescentado para atingir tamanho/cobertura alvo.

## Diagnósticos e ajustes desta fase

- Os testes internos e externos não apresentaram falhas de comportamento nesta fase; não houve alteração de aplicação, contrato anterior ou relaxamento de assertions.
- Primeira checagem Bash dentro do sandbox recebeu erro MSYS NtCreateDirectoryObject/0xC0000022. A mesma ferramenta fora dessa restrição funcionou; os roteiros completos foram executados com acesso autorizado a Docker/rede.
- Surefire 2.22.2 avisou que useModulePath era parâmetro desconhecido; removido do POM independente, sem desativar testes. O aviso de JAR vazio refere-se ao projeto apenas de testes, não ao artefato da loja.
- A primeira execução PowerShell não copiava os relatórios para o diretório da execução por uma flag de arquivamento não ativada. Corrigido; a versão final copia os relatórios atuais e registra snapshot/JDK, com nova execução aprovada.
- PpidChecker/NOOP do Surefire/Failsafe no Windows é diagnóstico não fatal visível nos dumps. As suítes completaram e produziram os resultados acima.
- O build nativo Linux está impedido pela ausência de JDK 17 no WSL. O roteiro rejeitou 21 como esperado; não foi instalado JDK, alterado serviço ou trocada a tecnologia para contornar a limitação.

## Estado local, revisão e próximo passo

- Ambiente local permanece saudável em 127.0.0.1:5432, com 6 produtos, 3 usuários e os mesmos 2 pedidos CANCELLED anteriores; MUG-001 conserva estoque 10. Nenhuma carga do avaliador entrou nesse volume.
- Os quatro projetos descartáveis foram removidos; os JARs de avaliação foram encerrados. Logs/relatórios permanecem nos diretórios de execução.
- Revisão humana desta entrega, commit completo e eventual tag estão pendentes com o autor. 4979132 identifica o código da aplicação; o futuro commit da Fase 5 identificará a consolidação completa.
- Próximo passo: revisar especificação/avaliador/roteiros e métricas, registrar commit candidato, conferir snapshot e preparar protocolo experimental. Fixar posteriormente versões alvo, Ark/modelo/prompt, orçamento/repetições/assistência e conteúdo exato do pacote. Nenhuma migração foi iniciada.

## Commit sugerido para o autor

Um commit atômico: **test: adiciona avaliação independente e consolida baseline candidata**.

Arquivos desta alteração (20):

~~~text
.gitattributes
.gitignore
AGENTS.md
docs/BASELINE.md
docs/CONTEXTO_TP.md
docs/DECISOES.md
docs/ESPECIFICACAO.md
docs/PLANO.md
docs/STATUS.md
evaluation/compose.yaml
evaluation/fixtures/seed.sql
evaluation/pom.xml
evaluation/README.md
evaluation/run.ps1
evaluation/run.sh
evaluation/SNAPSHOT.sha256
evaluation/src/test/java/br/ufmg/mes/evaluation/ApiClient.java
evaluation/src/test/java/br/ufmg/mes/evaluation/ShopContractTest.java
README.md
tools/SourceMetrics.java
~~~

Não incluir .env, target, evaluation/target, logs, caches ou temporários. Nenhum staging/commit foi feito pelo Codex.
