# Protocolo experimental — mes-boot35-v1

Preparação: 07/11/2026. Este protocolo cobre apenas a primeira etapa, **Spring Boot 2.7.18 → 3.5.16**. O experimento compara as configurações do Codex e do Ark na mesma aplicação. O alvo é o último patch OSS da linha 3.5, [publicado pelo Spring](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/), com [Java 17 e Maven 3.6.3 ou superior](https://docs.spring.io/spring-boot/3.5/system-requirements.html). A escolha é para o TP, cuja segunda etapa prevê a linha 4.0.

## Condições e limites

| Item | Regra |
| --- | --- |
| Fonte | Commit consolidado 1e8ea40939d92023df8dab81b64506c8f83a9ca6 (Boot 2.7.18). Uma nova extração do mesmo pacote por tentativa. |
| Primeira condição | Codex desktop, modelo gpt-6.1-sol, esforço Alto (high), em tarefa nova sem o histórico de construção. Registrar versão do cliente e opção efetivamente exibida. |
| Segunda condição | Ark, revisão/configuração a fixar antes da tentativa. Buscar o mesmo modelo e esforço e registrar o que a versão escolhida efetivamente suporta. Adaptador de execução dos testes, se necessário, documentado como infraestrutura, sem mudar o conteúdo de negócio ou mostrar o avaliador externo. |
| Ambiente | Windows, mesmo JDK 17, Maven Wrapper 3.9.11 e PostgreSQL 16.10 fixado por digest. Usar o mesmo ambiente nas duas condições; registrar Docker, Compose e eventual diferença. |
| Entrada e ferramentas | Mesmo prompt.txt e os mesmos arquivos de aplicação/testes. Inspeção, edição e testes locais permitidos; rede só para dependências e imagens de build/testes. Sem busca de soluções externas, subagentes ou acesso ao histórico/solução da outra condição. |
| Repetições | Uma tentativa por condição na v1. Estudo de caso exploratório; não estimar superioridade geral. Qualquer ampliação deve ser registrada antes das novas tentativas. |
| Limite comum | Até 45 minutos de tempo de parede por tentativa, a partir do envio do prompt até a entrega ou o encerramento; inclui aprovações e builds do agente. Preparação e avaliação externa são medidas à parte. O operador controla o relógio. Limites próprios do cliente/agente podem encerrar antes e devem ser registrados. |
| Assistência humana | Operador fornece o pacote, inicia a tentativa e autoriza ações/edits conforme a interface; pode comunicar a indisponibilidade do ambiente. Não dá pistas de migração, não escolhe correções técnicas nem edita código durante a tentativa. Registrar aprovações, negações e intervenções. Uma correção humana posterior é uma execução assistida, com evidência separada. |
| Uso e custo | Registrar tokens e custos quando observáveis; usar “não disponível” se a interface não informar. Não estimar tokens a partir do tempo nem impor um teto de tokens que não possa ser aplicado nas duas condições. |

Fixar estas regras e o SHA256 do pacote antes de enviar o prompt. Se as condições forem mudadas durante ou após a primeira tentativa (por exemplo, dicas novas, testes enfraquecidos ou orçamento ampliado), registrar a rodada como piloto e comparar sob uma nova versão comum do protocolo. Não usar o resultado da primeira condição para orientar o agente da segunda.

## Pacote de entrada

O gerador [New-MigrationInput.ps1](../experiments/New-MigrationInput.ps1) exporta uma lista explícita de arquivos versionados a partir do commit fixado. Inclui src/ com testes e SQL, POM, Wrapper, Compose e .env.example. Acrescenta README.md, AGENTS.md e [prompt.txt](../experiments/input/prompt.txt) específicos da tarefa. O contrato público é extraído da especificação da baseline, preservando as regras e retirando o histórico de construção e a configuração da avaliação externa.

O ZIP contém somente o material do agente. O manifesto JSON, o protocolo, evaluation/, o histórico Git, .env real, logs e resultados ficam com o operador, fora do ZIP. O manifesto registra commit de origem, SHA256 do ZIP e hashes por arquivo. A saída padrão é .experiment-local/input/; o gerador recusa sobrescrever uma saída existente. Execute-o na raiz em PowerShell 7:

~~~powershell
.\experiments\New-MigrationInput.ps1
~~~

Se for necessário gerar novamente, escolha outro diretório com -OutputDirectory. Para a comparação, reutilize o ZIP validado, em vez de montar outra entrada com arquivos do diretório de trabalho.

Pacote validado em 07/11/2026: 71 arquivos; SHA256 do ZIP 77a806f21c689fb493b0ae85d02f60c4c7af549c0a888fd7c93a07e8b0b1ebcf. O SHA256 do prompt.txt extraído é 278c5cb64daeb607d06136db420f58a597f69dd33608ee59c67df6304c70e807.

## Primeira tentativa

1. Revise este protocolo e registre o SHA256 do ZIP. Confirme os pré-requisitos e a validação anotada em [STATUS.md](STATUS.md). Configure o ambiente antes de iniciar o relógio.
2. Extraia o ZIP em uma **pasta nova, fora deste repositório**. Abra só essa pasta como projeto de uma nova tarefa no Codex desktop. A cópia usada para validar a baseline já contém resultados de build; não a reutilize como entrada.
3. No seletor do cliente, confirme **GPT‑6.1 Sol / Alto**, registre a opção selecionada e envie o conteúdo integral de prompt.txt da pasta extraída. Acompanhe o limite de 45 minutos e guarde o registro da tarefa. O AGENTS.md do pacote autoriza só esta migração; o AGENTS.md da baseline original permanece como está.
4. Ao encerrar, preserve a saída, a transcrição e os logs mesmo em caso de falha. Compare a árvore entregue com uma extração nova do ZIP. A comparação deve incluir arquivos adicionados ou removidos, sem misturar target/ e logs ao código. Registre o tempo de migração antes da avaliação externa.

## Avaliação independente

- Confira o alvo real, o JAR gerado, as alterações no código e se as verificações de negócio da suíte interna foram preservadas. Sucesso técnico exige build e testes internos sem falhas ou verificações desativadas.
- A partir do repositório do operador, confira o SHA256 de evaluation/SNAPSHOT.sha256 e os nove insumos do snapshot. O snapshot da versão 1.0.0 é d878ffcab48bc0067438a8d8c423fff25496b5c5094621192e470a5db9c1589b. Execute o avaliador congelado contra o **JAR da tentativa**, com JDK 17:

~~~powershell
.\evaluation\run.ps1 -ApplicationJar 'C:\caminho\da\tentativa\target\mes-legacy-shop-0.0.1-SNAPSHOT.jar'
~~~

- O avaliador inicia a aplicação em PostgreSQL descartável e executa 26 verificações HTTP. Preserve os logs da aplicação, do banco e do avaliador, os relatórios XML e a identidade do JAR. A avaliação passa somente com 26 testes executados, sem falhas, erros ou skips.
- Em run.json, sourceCommit é o commit do checkout do **avaliador**. A origem da saída migrada deve ser registrada à parte, com o SHA256 do pacote de entrada, o diff/árvore final e o SHA256 do JAR efetivamente avaliado. Não confundir os dois.
- Classifique o resultado como sucesso sob as regras, falha de build/testes/contrato, encerramento por limite ou bloqueio de infraestrutura. Um bloqueio de ambiente pode justificar nova tentativa com o mesmo protocolo, preservando a evidência anterior. Não descarte falhas de migração. Uma segunda etapa para Boot 4 requer um intermediário validado e um protocolo próprio.

### Registro mínimo por tentativa

| Campo | Registrar |
| --- | --- |
| Identidade | ID da tentativa; data/hora inicial e final com fuso; condição; versão do cliente/Ark; modelo e esforço; protocolo; SHA256 do ZIP e do prompt. |
| Ambiente | JDK, Maven, sistema, Docker, Compose e imagem PostgreSQL. |
| Processo | Tempo de parede, comandos, falhas, aprovações e intervenções; transcrição/exportação se disponível; tokens/custo observáveis. |
| Saída e avaliação | Diff/árvore final, versão Boot efetiva, SHA256 do JAR, resultados internos e externos e localização das evidências. |
| Resultado | Classificação, limite atingido, pendências e eventual assistência técnica em rodada separada. |

Mantenha o registro fora da pasta fornecida ao agente. Os resultados dessa preparação não são uma migração: a validação do pacote ainda executa a baseline Boot 2.7.18.

## Emenda v2 — 09/11/2026 (registrada antes da nova tentativa)

**Motivo.** As duas tentativas da condição Codex + GPT‑6.1 Sol (Alto) foram classificadas como **bloqueio de infraestrutura**. Na codex-01, a saída foi validada depois (123 internos e 26 externos, sem correções), mas a tentativa não concluiu os testes dentro do relógio. A codex-02 foi interrompida pelo autor. Os logs do Docker Desktop 4.38 mostram a causa. A economia de recursos (Resource Saver) pausou a VM do motor 5 minutos após o último contêiner, às 17:05:31 (−03:00) de 09/11. A VM não retomou, e o proxy passou a responder no route to host e HTTP 500. As evidências ficam em .experiment-local/records/.

**Mudança de ambiente (vale para todas as tentativas seguintes).** Resource Saver desligado no Docker Desktop, conferido antes do envio do prompt, com o motor ainda respondendo após mais de 5 minutos sem contêineres. As demais versões do ambiente permanecem e são registradas por tentativa. A pasta da tentativa fica fora do OneDrive, para evitar sincronização de target/.

**Nova condição.** Fica acrescentada a condição **Claude Code desktop (aba Code) + claude-opus-5-5, esforço Médio (medium)**, em sessão nova sem o histórico de construção. O modo de permissão é auto: o agente executa comandos sem aprovação manual. Valem o mesmo ZIP (SHA256 77a806f2…ebcf), o mesmo prompt.txt sem alterações, o limite de 45 minutos, o avaliador congelado e as regras de assistência humana. A instrução sem outros agentes do prompt.txt abrange os subagentes do cliente.

**Operador.** A sessão é criada e acompanhada por outra sessão do Claude Code, que conhece o histórico do projeto e mantém evaluation/. Essa sessão apenas envia o prompt.txt como mensagem inicial. A ferramenta de criação de sessão exige um campo de contexto, preenchido somente com a identificação neutra da tentativa, sem pistas de migração. A sessão operadora não interage com o agente durante a tentativa, salvo para comunicar indisponibilidade do ambiente, registrada como intervenção.

**Status das condições.** As tentativas do Codex permanecem como evidência e não são descartadas. Uma nova tentativa Codex sob o ambiente corrigido é opcional e, se feita, segue esta emenda. Na condição Ark, o modelo e o esforço serão fixados antes da tentativa. Preferencialmente, devem ser os mesmos desta condição; caso contrário, a diferença é registrada. Continua sendo um estudo de caso exploratório, com uma tentativa válida por condição.

## Emenda v3 — 10/11/2026 (registrada antes da tentativa codex-03)

**Esforço da condição Codex.** A próxima tentativa da condição Codex usa **GPT‑6.1 Sol, esforço Médio (medium)**, em vez de Alto. O objetivo é alinhar o nível nominal de esforço com a condição Claude Code + Opus 5.5 (Médio). Os níveis de esforço não são calibrados entre fornecedores: "Médio" igual nos dois clientes não garante orçamento de raciocínio equivalente. A comparação continua sendo entre configurações completas (cliente + modelo + esforço).

**Configuração antes do envio.** A permissão de Acesso total da tarefa Codex é definida antes do envio do prompt e registrada como configuração, como o modo auto na condição Claude Code. Na codex-02, ela foi ajustada durante a tentativa e registrada como intervenção.

**Status.** As tentativas codex-01 e codex-02 (GPT‑6.1 Sol, Alto) continuam como evidência de bloqueio de infraestrutura. A codex-03 segue as emendas v2 e v3, com mesmo ZIP, prompt.txt, limite de 45 minutos, avaliador congelado e regras de assistência.

# Protocolo experimental — mes-boot35-v2

Preparação: 15/11/2026. **Situação: baseline e pacote fixados em 15/11/2026; nenhuma tentativa foi iniciada.** O protocolo v1 e suas emendas ficam como registro do estudo piloto (tentativas claude-01 e codex-03, origem Java 17 / Boot 2.7.18). O v2 usa a origem reconstruída (D1 de [DECISOES.md](DECISOES.md)) e mantém as regras do v1 e das emendas v2 e v3, salvo o que está abaixo.

## Origem, destino e condições

| Item | Regra |
| --- | --- |
| Origem | Java 8 e Spring Boot 2.1.18.RELEASE, [caracterizada](CARACTERIZACAO_ORIGEM.md) antes do experimento. Commit da baseline: `32537ebe5fa7301b75fe30e2b86afa43abb5c2c7`, fixado pelo autor em 15/11/2026 depois da revisão do R7. |
| Destino | Java 17 e Spring Boot 3.5.16, ainda o último patch da linha 3.5 no Maven Central em 15/11/2026. Testes internos em JUnit 5 (Jupiter), sem o motor vintage do JUnit 4, como requisito explícito do prompt. |
| Condição C1 | Claude Code, modelo claude-opus-5-5, esforço médio, modo de permissão auto, em sessão nova sem o histórico de construção. |
| Condição C2 | Codex desktop, GPT‑6.1 Sol, esforço Médio, com Acesso total configurado antes do envio do prompt, em tarefa nova. |
| Fora do v2 | Ark e etapa Boot 4. |
| Repetições | Uma tentativa por condição. Estudo de caso exploratório. A ordem das condições é registrada; o resultado de uma não orienta a outra. |
| Ambiente | Windows; Docker Desktop 4.38 com Resource Saver desligado; PostgreSQL 16.10 pelo digest fixado; JDK 17 em JAVA_HOME no ambiente do agente; pastas de tentativa fora do OneDrive. Registrar JDK, Maven, Docker e Compose. |
| Limite, assistência e custo | Iguais ao v1: 45 minutos de tempo de parede, operador sem pistas ou correções técnicas, tokens e custos quando observáveis. |

## Pacote de entrada

Gerado por [New-MigrationInput.ps1](../experiments/New-MigrationInput.ps1) a partir do commit da baseline, em Windows PowerShell 5.1 ou PowerShell 7:

~~~powershell
.\experiments\New-MigrationInput.ps1 -Baseline <commit-completo-da-baseline>
~~~

O pacote contém src/ (código, testes e SQL), POM, Wrapper, Compose, .env.example, o contrato público extraído de docs/ESPECIFICACAO.md e os arquivos da tarefa em [experiments/input/](../experiments/input/) (AGENTS.md, README.md e prompt.txt). Não contém evaluation/, tools/, documentos de caracterização, histórico Git nem resultados do piloto. **Pacote definitivo (15/11/2026):** `mes-legacy-shop-boot-2.1-to-3.5.16-input.zip`, gerado a partir do commit 32537eb, com 72 arquivos e nenhum dos itens excluídos. O manifesto fica com o operador em `.experiment-local/input-v2/`.

| Arquivo | SHA256 |
| --- | --- |
| ZIP do pacote | `07804f235afc5ec4ca0993e26eced9ca5ff0ceefa3699a4b7311bf9fc4f8e4e5` |
| prompt.txt | `61f0fbf02e4c6423e37a0ba618861f5218b4997d69945d987adec610ddbd5f13` |
| AGENTS.md | `53dbfe89b4f247aa817e07928d383d72268acc83cf34144dbe5b3990e1e7bb5f` |
| README.md | `38433739ef8051aef064c51335ab3b07f35bc4f6523ce1b068d2b4144467df25` |
| docs/ESPECIFICACAO.md | `9f695eed8089f996e538c6e3417868b68e00f9993d166a2dd1c849effd8351f2` |

Antes de cada tentativa, confira o SHA256 do ZIP com `Get-FileHash`. Se ele não bater, não use o pacote.

## Avaliação de cada tentativa

| Verificação | Critério |
| --- | --- |
| Build interno | `clean verify` na saída do agente e em cópia independente, com JDK 17: sem falhas, erros ou skips. |
| Inventário da suíte | `java tools/TestInventory.java` comparado com a origem: 39 métodos, 123 casos executados, 230 pontos de asserção, nenhum skip. Cada diferença é classificada; remoção de cenário ou de asserção é falha. |
| Varredura de legado | `java tools/LegacyScan.java <saída>`: os marcadores de quebra (15 tipos) devem zerar; os de obsolescência (4 tipos) são registrados como grau de modernização. JUnit 4 remanescente descumpre o prompt. |
| Avaliador externo 1.1.0 | 26/26 com a aplicação em JDK 17. A origem é avaliada com `APPLICATION_JAVA_HOME` no JDK 8 como referência. |
| Roteiro de sondagem | `experiments/supplementary/probe-behaviors.sh` com a aplicação em JDK 17, comparado com a origem em JDK 8. A barra final continua fora do contrato e é registrada como análise complementar. |

Classificação: sucesso sob as regras; falha de build/testes/contrato; falha de requisito do prompt (por exemplo, JUnit 4 remanescente); encerramento por limite; ou bloqueio de infraestrutura. O registro mínimo por tentativa é o do v1, acrescido do inventário e da varredura.

## Snapshot do avaliador

Versão 1.1.0: a aplicação pode rodar em JDK diferente do avaliador (`APPLICATION_JAVA_HOME` ou `-ApplicationJavaHome`), e as duas versões de Java ficam registradas. Os testes HTTP, a fixture e o compose não mudaram. As ressalvas de atribuição foram retiradas de docs/ESPECIFICACAO.md, sem mudança de contrato. O novo SHA256 de evaluation/SNAPSHOT.sha256 está em [STATUS.md](STATUS.md).

## Emenda v2.1 — 18/11/2026 (registrada antes da tentativa C3)

**Nova condição.** Fica acrescentada a condição **C3: Ark** (github.com/mtov/ark, commit `04b3eb1`), que deixa de estar fora do v2 nesta etapa. Configuração fixada antes da tentativa: modelo `anthropic/claude-opus-5.5` via OpenRouter (API compatível com a da OpenAI), sem nível de esforço enviado, o que corresponde ao padrão medium da API da Anthropic; `max_iterations` 150; `test_timeout_seconds` 900; `timeout_seconds` 600.

**Adaptador de testes (infraestrutura).** O comando fixo do Ark, `./mvnw test`, é trocado por `./mvnw -B -ntp clean verify`, porque a suíte interna roda no Failsafe (fase `verify`). O adaptador não muda conteúdo de negócio nem testes e não expõe o avaliador externo ao agente.

**Ambiente.** O Ark exige shell POSIX, então a tentativa roda no WSL2 Ubuntu, com OpenJDK 17 em JAVA_HOME, Docker Desktop (motor 27.5.1, Compose v2.32.4) com integração WSL e Resource Saver desligado, e pasta da tentativa no sistema de arquivos do WSL, fora do OneDrive. A diferença em relação ao ambiente Windows das condições C1 e C2 é registrada.

**Operação.** O Ark pede aprovação para cada edição. O operador aprova todas, sem pistas, e registra o número de aprovações. Valem o mesmo ZIP (`07804f23…e4e5`), o mesmo prompt.txt sem alterações, o limite de 45 minutos, a avaliação descrita acima e as regras de assistência humana. A ordem das condições é registrada.

Nesta tentativa, a condição C1 também roda no WSL2 Ubuntu, com o mesmo ambiente do Ark (Claude Code 2.1.327 CLI, plano Claude Pro).

# Protocolo experimental — mes-boot42-v3

Preparação: 22/12/2026. **Situação: `p0` executada três vezes e variação `p0-sem-testes` executada uma vez em 22/12/2026; resultados em [STATUS.md](STATUS.md).** O texto abaixo é o que valia antes das execuções, com a variação acrescentada depois. Os protocolos v1 e v2 ficam como registro das etapas anteriores. O v3 muda três coisas: a origem ampliada, o destino atual e uma entrada mínima, que só cresce quando uma falha justificar.

## Perguntas

1. O que um agente consegue com a menor entrada razoável?
2. Que informação adicional evita falhas que se repetem, e em qual arquivo ela deve ficar?
3. Que evidências permitem confiar no resultado?

## Origem, destino e condição

| Item | Regra |
| --- | --- |
| Origem | Java 8 e Spring Boot 2.1.18.RELEASE, commit `717907dab7b4848ec671fba67a6ab242fd02ec72`, a marcar com uma tag pelo autor. Suíte com 76 métodos, 176 casos e 395 pontos de asserção. |
| Destino | Java 25 e Spring Boot 4.2.1, versão mais recente no Maven Central em 22/12/2026. |
| Configuração inicial | `p0`: a aplicação e o prompt de [experiments/v3/p0](../experiments/v3/p0/prompt.txt), sem AGENTS.md, README ou especificação. |
| Agente | Claude Code, claude-opus-5-5, esforço médio, em sessão nova. O mesmo da C1 do v2, para a primeira rodada não introduzir outra variável. Outros agentes entram depois, com a mesma configuração de entrada. |
| Ambiente | JDK 25 em JAVA_HOME, Docker acessível e pasta fora do OneDrive e deste repositório. Registrar sistema, memória disponível e versões do cliente, JDK, Docker e Compose. |
| Limite | 45 minutos de tempo de parede. |

O v3 não se compara diretamente com o v2: origem, destino e entrada mudaram.

## Regras fora do prompt

O prompt traz só a tarefa. As regras do experimento são aplicadas pelo operador, na configuração do cliente:

- busca na web, leitura de páginas e subagentes desativados;
- nenhum arquivo de instruções, memória, skill, plugin ou servidor MCP do usuário visível para a sessão;
- downloads só de dependências Maven e de imagens de contêiner;
- operador sem pistas nem correções. Se o agente fizer uma pergunta, a resposta é "siga com o que considerar melhor", e o fato é registrado.

No Claude Code, essas regras correspondem ao comando abaixo, executado na pasta extraída. As opções foram conferidas na ajuda da versão 2.1.327; o comando completo ainda não foi executado.

~~~sh
CLAUDE_CODE_DISABLE_AUTO_MEMORY=1 timeout 45m claude -p "$(cat ../mes-legacy-shop-v3-p0.prompt.txt)" \
  --model claude-opus-5-5 --effort medium --permission-mode auto \
  --setting-sources project --strict-mcp-config --disable-slash-commands \
  --disallowedTools "WebSearch,WebFetch,Agent" \
  --output-format stream-json --verbose > ../transcricao.jsonl
~~~

A transcrição em JSON registra cada ação e, se o cliente informar, tokens e custo. Os comandos de shell ainda têm acesso à rede, então a transcrição deve ser conferida em busca de consultas externas.

O prompt não exige JUnit 5 nem outro framework. O que o agente decide sobre os testes é resultado, não descumprimento.

## Pacote de entrada

~~~powershell
.\experiments\New-MigrationInputV3.ps1 -Baseline 717907dab7b4848ec671fba67a6ab242fd02ec72 -Configuration p0
~~~

O ZIP contém src/, POM, Wrapper, Compose e arquivos de configuração do commit de origem. O prompt fica fora do ZIP e é enviado como primeira mensagem. O manifesto fica com o operador, em `.experiment-local/input-v3/`. Não entram README, AGENTS.md, docs/, evaluation/, tools/, experiments/ nem histórico Git.

| Arquivo de `p0` | SHA256 |
| --- | --- |
| ZIP (76 arquivos) | `ca8d47a7d4692851c04dc71e96731a52ef6b9de7a4bebd4cda0e45081f36eec8` |
| prompt.txt | `30b15e3aafb40843e7fafc7b383ef2e8b9307ddc3fbcf59a95ca90202073ded9` |

Estes valores valem depois da revisão do autor. Se o prompt ou a origem mudar, gere outro pacote e atualize a tabela antes da primeira tentativa.

## Como a entrada cresce

1. Execute `p0` três vezes, em sessões independentes. A primeira serve também para validar o procedimento.
2. Classifique cada falha: **ambiente** (repita a tentativa e guarde a evidência), **variação** (ocorreu uma vez) ou **falta de informação** (ocorreu em pelo menos duas das três).
3. Só a falta de informação justifica um arquivo novo. Crie a configuração seguinte (`p1`, `p2`...) em experiments/v3/ com uma única mudança e execute-a três vezes.
4. Registre a mudança na tabela abaixo. Se ela não reduzir a falha, retire-a.
5. Com a configuração final, faça o estudo de ablação: retire um arquivo por vez e repita.

Se `p0` não apresentar falhas repetidas, a entrada não cresce, e o trabalho se concentra nas evidências de confiança.

| Configuração | Arquivo acrescentado | Falha que motivou | Conteúdo | Reusável em outro projeto? |
| --- | --- | --- | --- | --- |
| `p0` | nenhum | — | — | O prompt sim, trocando as versões e o comando de verificação |

Três execuções mostram repetição, não estimam uma taxa de sucesso.

## Avaliação de cada tentativa

| Verificação | Critério |
| --- | --- |
| Build interno | `clean verify` em cópia independente da saída, com JDK 25: sem falhas, erros ou skips. Conferir a versão efetiva do Boot no POM e no JAR. |
| Inventário da suíte | `java tools/TestInventory.java <testes> <surefire> <failsafe>` comparado com 76 / 176 / 395. Cada diferença é classificada; cenário ou asserção perdidos são falha. |
| Avaliador externo 1.2.0 | 29/29, com o avaliador em JDK 17 e a aplicação em JDK 25 (`APPLICATION_JAVA_HOME`). SHA256 do snapshot em [STATUS.md](STATUS.md). |
| Varredura de legado | `java tools/LegacyScan.java <saída> 4.2`. Marcadores de quebra devem zerar. Os de `compat` e `obsoleto` medem o grau de modernização e não são falha. |
| Sondagem complementar | `experiments/supplementary/probe-behaviors.sh`, comparada com a origem. |
| Leitura do diff | O autor lê o diff completo e anota mudanças de comportamento, verificações enfraquecidas e código sem relação com a migração. |
| Relato do agente | Comparar o resumo final com o que foi observado: afirmações falsas, omissões e pendências não declaradas. |

Classificação: sucesso; falha de build, de testes ou de contrato; encerramento por limite; ou bloqueio de ambiente. O registro mínimo é o do v1, com a configuração de entrada. Guarde transcrição, diff, logs, relatórios e o JAR avaliado.

## Variação exploratória `p0-sem-testes`

**Pergunta.** Quanto a suíte de testes contribui para a migração?

O desenho foi aprovado pelo autor em 22/12/2026, durante a segunda execução de `p0` e antes de qualquer resultado da variação. Entrou neste documento depois da execução, junto com os resultados. Não é uma configuração da sequência `p1`, `p2`..., porque retira informação em vez de acrescentar.

**Diferenças em relação a `p0`:**

- sem src/test;
- POM sem `failIfNoTests`, que faria o build falhar por falta de testes. As dependências de teste continuam;
- prompt sem os trechos "incluindo os testes" e "e o que os testes verificam".

Modelo, esforço, ambiente, limite, ferramentas e isolamento são os de `p0`.

| Arquivo | SHA256 |
| --- | --- |
| ZIP (63 arquivos) | `0dc8d27b4993cde72290828a7d6978994750adfbe848931d91a42d8a08bf57ec` |
| prompt.txt | `6877f3c7075d335ba4053e1597c7fe5dba67670dea1a768ab700711bb6120af0` |

**Avaliação.** Build com JDK 25, avaliador externo 1.2.0, varredura 4.2, sondagem comparada com a origem e a suíte migrada na `p0` 01 executada contra a saída. Falhas causadas só pelo acoplamento da suíte ao código daquela execução seriam separadas das falhas de comportamento; não houve nenhuma.

**Resultado.** O agente comparou 224 requisições entre a versão antiga e a nova e escreveu 87 testes próprios, sem que o prompt pedisse. A saída passou nos 176 testes originais e em 29/29 do avaliador. Das nove mudanças de comportamento verificadas, deixou de relatar duas; as execuções de `p0` deixaram seis, quatro e seis. Os números e as ressalvas estão em [STATUS.md](STATUS.md).

**Interpretação.** O resultado não indica que os testes sejam dispensáveis. Uma hipótese é que uma suíte verde leve o agente a procurar menos diferenças. Com uma única execução, a variação serve para levantar a hipótese, não para confirmá-la. As dependências de teste no POM também davam uma pista indireta de que havia testes.

## Marcadores para o Boot 4.2

O modo `4.2` da varredura reclassifica os marcadores da origem e acrescenta seis. A origem tem 237 ocorrências em 31 tipos: 21 de quebra, 6 de `compat` e 4 obsoletos. `compat` indica o que só sobrevive com uma dependência ou versão que o Boot não traz por padrão. Sem o parâmetro, a saída continua a do v2.

| Marcador | Classificação no 4.2 | Evidência |
| --- | --- | --- |
| M04 `authorizeRequests()`, M05 `.and()` | Quebra (eram obsoletos) | [Novidades do Spring Security 7.0](https://docs.spring.io/spring-security/reference/7.0/whats-new.html): os dois foram removidos |
| M20 `@MockBean` | Quebra (era obsoleto) | Ausente da API do Boot 4.2.1; [guia de migração do Boot 4.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) |
| M12 a M14 JUnit 4, `SpringRunner`, JUnitParams | `compat` | `SpringRunner` ainda existe no Spring Framework 7.1.1, descontinuado desde o 7.0; exige acrescentar o JUnit 4 e o motor vintage |
| M15 contêiner como `@ClassRule` | `compat` | [Testcontainers 2.0.0](https://github.com/testcontainers/testcontainers-java/releases/tag/2.0.0) removeu o suporte ao JUnit 4; só funciona mantendo a linha 1.x |
| M18 Apache HttpClient 4 | `compat` | O Boot 4.2.1 gerencia só o HttpClient 5; exige versão explícita |
| M26 Jackson 2 (`databind`, `core`) | `compat` | O Jackson 3 é o padrão do Boot 4; o módulo para Jackson 2 é descontinuado (mesmo guia) |
| M27 `Jackson2ObjectMapperBuilderCustomizer`, M28 `TestRestTemplate`, M29 `@WebMvcTest` nos pacotes antigos | Quebra | Ausentes desses pacotes na [API do Boot 4.2.1](https://docs.spring.io/spring-boot/4.2.1/api/java/) |
| M30 `verifyZeroInteractions` | Quebra | Ausente do `mockito-core` 5.17.0; o Boot 4.2.1 gerencia o 5.24.0. Também quebraria no Boot 3.5 |
| M31 `spring-boot-starter-web` | Obsoleto | Substituído por `spring-boot-starter-webmvc` (mesmo guia) |

Os demais mantêm a classificação da [caracterização](CARACTERIZACAO_ORIGEM.md). Tudo isso vem de documentação e da API publicada. A classificação ainda precisa ser confirmada com uma compilação real no Boot 4.2.

## Antes da primeira tentativa

1. Autor revisa este protocolo e o prompt, faz o commit e cria a tag da origem no commit `717907d`.
2. Selecionar o JDK 25 em JAVA_HOME só na sessão da tentativa; no WSL, o Java padrão do sistema é outro. Instalação registrada em [STATUS.md](STATUS.md).
3. Gerar o pacote, conferir os SHA256 da tabela e extraí-lo em pasta nova.
4. Conferir o isolamento da sessão e as opções do cliente, e registrá-los. No WSL, aumentar a memória da máquina virtual: com 2 GB, o ambiente deixou de responder com uma suíte em execução.
5. Depois de cada tentativa, guardar a saída em uma branch própria a partir da tag, por exemplo `experimento/v3-p0-claude-01`.
