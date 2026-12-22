# Especificação

## Estado do contrato

As Fases 1 a 4 implementam saúde, catálogo, segurança/administração e pedidos. Resultados reais em STATUS.md. O contrato da Fase 4 abaixo concretiza as propostas do autor.

## Fundação implementada

API local em 127.0.0.1:8080, configurável por SERVER_PORT. GET /actuator/health é público, retorna 200 com {"status":"UP"} quando os indicadores, inclusive conexão JDBC, estão saudáveis. O Actuator responde 503 quando o estado agregado é DOWN; detalhes e componentes não são expostos. Outros endpoints Actuator não são expostos. Spring Security controla autenticação, autorização e CSRF conforme o contrato da Fase 3 abaixo.

PostgreSQL 16, esquema shop, instantes JDBC em UTC, Hibernate ddl-auto=validate e inicialização SQL automática da aplicação desativada. Product está mapeado em shop.products pelos SQL V002 e V005. O esquema é validado na inicialização, sem criação/atualização automática de tabelas. Há testes de conexão, catálogo HTTP, persistência e rejeição de esquema divergente; os resultados efetivos constam de STATUS.md. A porta local do banco é 5432 por solicitação do autor.

## Modelo das Fases 1 a 4

| Entidade | Dados |
| --- | --- |
| AppUser | Long id, nome, email único, hash BCrypt, perfil ADMIN/CUSTOMER, ativo |
| Product | Long id, SKU único, nome, descrição opcional, preço, estoque inteiro, ativo |
| PurchaseOrder | Long id, cliente AppUser, CREATED/CANCELLED, criação, cancelamento, total |
| OrderItem | Long id, pedido, produto, quantidade, preço contratado, subtotal |

Valores em BRL com BigDecimal e duas casas; nunca float/double. Instantes em UTC. Representação HTTP: ISO-8601 com Z, por exemplo 2026-10-15T12:00:00Z; nomes de campos no contrato da Fase 4. Não há cliente separado de AppUser CUSTOMER nem pagamento simulado.

## Regras de negócio a preservar

- Produtos: preço positivo, estoque não negativo, SKU único; catálogo somente de ativos. Só ADMIN cria/edita/define estoque. Inativação preserva histórico; sem exclusão física.
- Pedido pertence ao usuário autenticado; corpo não define proprietário. Pelo menos um item, quantidades inteiras positivas e nenhum produto repetido.
- Servidor calcula preços, subtotais e total. Produtos devem existir, estar ativos e ter estoque. Um item inválido desfaz todos os efeitos da operação.
- Pedido e baixa de estoque são transacionais; duas compras do último item devem produzir somente um sucesso, sem estoque negativo. Estratégia definida no contrato da Fase 4.
- Preço contratado é preservado após reajustes. CUSTOMER consulta/cancela somente os próprios pedidos; ADMIN pode consultar/cancelar quaisquer pedidos.
- Cancelamento repõe estoque uma vez; repetição retorna o pedido cancelado sem reposição adicional.
- Resumo conta/soma pedidos não cancelados, com início inclusivo e fim exclusivo. Filtros por cliente, situação e período.
- HTTP Basic e BCrypt com usuários do banco. Dois clientes e um administrador locais de demonstração. Sem cadastro público, JWT/OAuth ou provedor externo. Política de CSRF e sessão definida na Fase 3 abaixo.

## Rotas por fase

| Método e rota | Acesso | Fase |
| --- | --- | --- |
| GET /actuator/health | Público | 1, entregue |
| GET /api/products | Público, ativos paginados | 2, implementado |
| GET /api/products/{id} | Público, ativo | 2, implementado |
| GET /api/me | Autenticado, sem hash/senha | 3, implementado |
| GET /api/csrf | Autenticado, cookie e token para escritas | 3, implementado |
| POST /api/admin/products | ADMIN | 3, implementado |
| PUT /api/admin/products/{id} | ADMIN, nome/descrição/preço/ativo | 3, implementado |
| PATCH /api/admin/products/{id}/stock | ADMIN, estoque absoluto | 3, implementado |
| GET /api/admin/products/export | ADMIN, catálogo completo em XML | Complementar, implementado |
| POST /api/orders | CUSTOMER | 4, implementado |
| GET /api/orders | CUSTOMER, próprios paginados | 4, implementado |
| GET /api/orders/{id} | Proprietário ou ADMIN | 4, implementado |
| POST /api/orders/{id}/cancel | Proprietário ou ADMIN | 4, implementado |
| GET /api/admin/orders | ADMIN, filtros/paginação | 4, implementado |
| GET /api/admin/reports/orders | ADMIN, resumo no período | 4, implementado |

Criações: 201. Consultas, atualizações e cancelamentos: 200. Entrada inválida: 400. Recurso ausente ou pedido de outro cliente: 404. Conflitos de negócio (SKU/estoque): 409. Ausência/falha de autenticação: 401; acesso administrativo por cliente: 403. Erros de domínio/validação usarão code, message e fieldErrors quando cabível. Respostas de segurança e precedência de CSRF estão definidas no contrato da Fase 3 abaixo.

Exemplo de criação de pedido: {"items":[{"productId":1,"quantity":2}]}. Não enviar preço, total ou customerId. Exemplo de erro: {"code":"INSUFFICIENT_STOCK","message":"Estoque insuficiente"}. Códigos, DTOs, filtros e paginação constam dos contratos abaixo; sua consolidação para avaliação externa pertence à Fase 5.

## Verificações e avaliação futura

Catálogo ativo/inativo; administração bloqueada para cliente; valores e baixa de estoque; rollback de pedido com item inválido; isolamento de dois clientes; preço histórico; cancelamento repetido; quantidade/SKU/estoque inválidos; concorrência pelo último item; filtros e resumo com cancelados. Usar assertions de comportamento e PostgreSQL real, sem testes de getters/setters ou mocks como prova do banco.

Na Fase 5, evaluation/ será projeto separado com JUnit 5 e cliente HTTP Java 17, sem dependência interna do Spring. Não haverá endpoints especiais para resetar dados ou ignorar segurança. Congelar contratos e avaliador antes do experimento; medir JaCoCo sem meta arbitrária.

## Fora do escopo

Frontend, pagamento real, frete, cupons, integração externa, mensageria, microsserviços, cadastro público, recuperação de senha, autenticação social, nuvem e IA no produto.

## Contrato do catálogo — Fase 2

Autorização do autor em 15/10/2026: prosseguir para o Catálogo e retornar a porta local do PostgreSQL a 5432. Os detalhes abaixo são decisões de implementação dentro desse escopo. A execução dos testes e a revisão do autor são registradas separadamente em STATUS.md.

- GET /api/products: público, somente ativos, ordem fixa id crescente. page começa em 0, padrão 0, máximo 1.000.000; size padrão 20, entre 1 e 100. Parâmetros omitidos ou vazios usam os padrões. O teto de page mantém o offset dentro do intervalo aceito pelo JPA. Ordenação configurável não faz parte deste contrato.
- Resposta 200: {"content":[{"id":1,"sku":"MUG-001","name":"Caneca MES","description":null,"price":39.90,"stockQuantity":10}],"page":0,"size":20,"totalElements":1,"totalPages":1}. Página além do resultado retorna content vazio com totais preservados; catálogo vazio tem totalPages=0.
- GET /api/products/{id}: ID Long positivo; retorna os mesmos seis campos de produto. Ativo sem estoque continua visível. Produto ausente ou inativo retorna 404 com {"code":"PRODUCT_NOT_FOUND","message":"Produto não encontrado"}.
- Parâmetro fora dos limites, não inteiro ou fora do intervalo do tipo retorna 400 com code INVALID_REQUEST, message "Parâmetros inválidos" e fieldErrors, por exemplo [{"field":"size","message":"deve estar entre 1 e 100"}]. Mensagens específicas constam das respostas; não há stack trace público.
- Product: id Long gerado por identidade, sku não branco com até 64 caracteres e unicidade sensível a maiúsculas/minúsculas; name não branco até 160; price BigDecimal positivo com no máximo 17 dígitos inteiros e 2 fracionários; stockQuantity inteiro não negativo; active boolean obrigatório. Banco: shop.products, numeric(19,2), checks de preço/estoque/texto e unique de SKU. Não há exclusão física; as rotas de escrita foram acrescentadas na Fase 3.
- Dados locais são uma carga explícita e repetível por SKU, sem sobrescrever alterações de produtos existentes. Fixtures do teste são independentes dessa carga. V001 de esquema permanece intacto; V002 cria products.
- Aceitação: ativos/inativos, totais/paginação, detalhe/404, parâmetros inválidos, persistência decimal exata, validações/restrições reais e falha de inicialização por divergência de esquema. Esse foi o escopo da Fase 2; segurança/administração foram acrescentadas na Fase 3 e pedidos na Fase 4.

## Contrato da Fase 3 — Segurança e administração

Autorizado pelo autor após o commit f452ab5. As escolhas rotineiras abaixo são de implementação. Pedidos continuam fora desta fase.

- AppUser: id Long/IDENTITY, name até 160, email canônico minúsculo até 254 e único, password_hash BCrypt de 60 caracteres, role ADMIN/CUSTOMER e active obrigatório. SQL V003; sem cadastro público ou API de usuários.
- HTTP Basic consulta usuários e situação ativa no banco em cada requisição; BCrypt custo 10. Não há sessão de autenticação, login por formulário, JWT ou logout de sessão. O cookie CSRF não autentica e não há JSESSIONID.
- GET /api/me exige autenticação e retorna somente {"id":1,"name":"Administrador local","email":"admin@local.test","role":"ADMIN"}. Não expor senha, hash ou entidade JPA.
- GET /api/csrf é uma rota funcional autenticada para obter {"headerName":"X-XSRF-TOKEN","token":"..."}, com Cache-Control no-store. Antes de cada escrita, obter/renovar o token: a autenticação Basic pode rotacionar o cookie CSRF. Preservar as atualizações do cookie XSRF-TOKEN (HttpOnly, Path=/) e enviar seu token no cabeçalho informado, junto com Basic, em POST/PUT/PATCH/DELETE. CSRF permanece habilitado; não é endpoint especial de teste.
- Falha/ausência de autenticação: 401 AUTHENTICATION_REQUIRED com WWW-Authenticate Basic. Cliente em operação administrativa: 403 FORBIDDEN. CSRF ausente/inválido: 403 CSRF_INVALID; esse filtro precede autenticação e pode rejeitar escrita antes da verificação de credenciais. Uma escrita com CSRF válido e sem autenticação retorna 401. Credenciais inválidas também são rejeitadas em rotas públicas se enviadas.
- Só GET de saúde/catálogo é público. Rotas de usuário/CSRF exigem autenticação; /api/admin/** exige ADMIN; demais acessos são negados por padrão (401 anônimo/403 autenticado), inclusive /actuator/env. A asserção anterior de 404 desse endpoint passa a verificar 401 sem exposição, por essa política explícita. /error permite apenas o tratamento de erros padrão.
- POST /api/admin/products: corpo obrigatório {"sku":"BOOK-001","name":"Livro","price":59.90,"stockQuantity":10,"active":true}; retorna 201 com os seis campos públicos e active. description é opcional (ver Recursos complementares). SKU duplicado retorna 409 SKU_ALREADY_EXISTS, inclusive pela restrição do banco.
- PUT /api/admin/products/{id}: corpo completo {"name":"Livro revisado","description":"Segunda edição","price":69.90,"active":false}; retorna 200 com resposta administrativa. SKU e estoque não podem ser alterados por essa rota; inativar preserva a linha e oculta no catálogo.
- PATCH /api/admin/products/{id}/stock: {"stockQuantity":5}; define quantidade absoluta não negativa, retorna 200 com resposta administrativa. Não exclui produto. IDs positivos; recurso ausente retorna 404 PRODUCT_NOT_FOUND, inclusive na administração.
- Nome/SKU não brancos, limites da Fase 2, dinheiro com até 17 dígitos inteiros/2 fracionários, estoque inteiro e flags booleanas. Campos obrigatórios ausentes/nulos, JSON inválido, propriedades desconhecidas ou coerções de tipo retornam 400 INVALID_REQUEST. Valores de validação têm fieldErrors; erros de JSON não incluem detalhes internos.
- Escritas administrativas são transacionais. Atualizações bloqueiam a linha do produto para não sobrescrever estoque/detalhes lidos por outra atualização administrativa. O controle de concorrência de pedidos está definido e testado na Fase 4.
- Carga local V002__users.sql: um ADMIN e dois CUSTOMER, senhas exclusivamente de demonstração documentadas no README, somente hashes no SQL. Carga explícita e repetível por email, sem sobrescrever contas existentes. Testes usam dados e senha próprios, sem mocks de autenticação ou bypass de CSRF.

## Contrato da Fase 4 — Pedidos

Autorizado pelo autor após o commit 6778cd2 da Fase 3. São decisões de implementação no escopo proposto. Resultados reais em STATUS.md.

- POST /api/orders: somente CUSTOMER, corpo {"items":[{"productId":10,"quantity":2}]}; entre 1 e 100 itens não nulos, IDs Long positivos distintos e quantidades Integer positivas. Não aceita customerId, preços, total ou campos desconhecidos. Retorna 201 e Location /api/orders/{id}.
- Resposta: {"id":1,"customerId":2,"status":"CREATED","createdAt":"2026-10-15T12:00:00Z","cancelledAt":null,"total":39.80,"items":[{"productId":10,"quantity":2,"unitPrice":19.90,"subtotal":39.80}]}. Não contém usuário, hash ou entidade JPA. Itens ordenados por productId; instantes UTC ISO-8601 com Z, persistidos com precisão de microssegundos. cancelledAt é null até cancelar.
- GET /api/orders: somente CUSTOMER, exclusivamente os próprios pedidos. GET /api/orders/{id}: proprietário ou ADMIN. Ausente e pertencente a outro cliente têm o mesmo 404 ORDER_NOT_FOUND. ADMIN usa a listagem administrativa e não cria compras.
- POST /api/orders/{id}/cancel: proprietário ou ADMIN, sem corpo; 200 com o pedido. CREATED passa a CANCELLED, registra cancelledAt e restitui cada quantidade uma vez, mesmo com chamadas simultâneas ou repetidas. Produto inativo também recebe restituição. CREATED/CANCELLED são os únicos estados.
- Compra: produto inexistente retorna 404 PRODUCT_NOT_FOUND; inativo 409 PRODUCT_INACTIVE; estoque insuficiente 409 INSUFFICIENT_STOCK. Produto repetido retorna 400 INVALID_REQUEST. Qualquer falha desfaz pedido, itens e todas as baixas. Preços são lidos no servidor e preservados nos itens.
- Estoques usam Integer não negativo. Se uma reposição ultrapassar Integer.MAX_VALUE, cancelamento retorna 409 STOCK_LIMIT_EXCEEDED sem efeitos parciais; o administrador pode corrigir o estoque absoluto e repetir.
- BigDecimal com escala 2, sem arredondamento: unitPrice numeric(19,2); subtotal/total numeric(38,2), suficientes para até 100 produtos nos limites atuais de preço e quantidade.
- Compra bloqueia linhas de produtos com PESSIMISTIC_WRITE em ordem crescente de ID na mesma transação da gravação. Cancelamento bloqueia primeiro o pedido e depois os produtos na mesma ordem. Administração usa os mesmos bloqueios de produto. Nenhum lock apenas em memória ou retry para esconder falha.
- GET /api/admin/orders: ADMIN, filtros opcionais customerId positivo, status CREATED/CANCELLED, start/end (Instant ISO-8601 com Z). Filtros combinados por AND sobre createdAt. start inclusivo, end exclusivo; quando ambos presentes, start deve ser anterior a end. Cliente inexistente retorna página vazia.
- Ambas as listas: page padrão 0, entre 0 e 1.000.000; size padrão 20, entre 1 e 100; ordem id decrescente. Envelope content/page/size/totalElements/totalPages como no catálogo; página além do resultado mantém totais e content vazio.
- GET /api/admin/reports/orders: ADMIN, filtros opcionais customerId/start/end com a mesma semântica. Sem datas considera todo o histórico. Sempre exclui CANCELLED, independentemente da data do cancelamento. Retorna {"orderCount":0,"total":0.00} quando vazio; soma valores contratados.
- Datas, status, IDs e paginação inválidos retornam 400 INVALID_REQUEST com fieldErrors quando aplicável. Credenciais, perfis e CSRF seguem a Fase 3; escritas exigem token/cookie reais.
- V004 acrescenta purchase_orders e order_items, FKs sem exclusão em cascata, checks de valores/estado/quantidade e unicidade (order_id, product_id). SQL anterior imutável; Hibernate validate sem migração automática.
- Aceitação: cálculos/estoques, rollback multitem, histórico de preço, isolamento, perfis/CSRF, cancelamento repetido e simultâneo, disputa HTTP pelo último item, filtros/resumo com limites de período/cancelados e banco novo.

## Recursos complementares do catálogo e da operação

- Descrição do produto: campo description, texto opcional de 1 a 2.000 caracteres, sem formatação; o conteúdo é preservado como enviado, inclusive quebras de linha. Aparece nas respostas públicas e administrativas, com null quando ausente. SQL V005 acrescenta a coluna TEXT e a restrição de tamanho; produtos existentes ficam sem descrição.
- POST /api/admin/products aceita description. PUT /api/admin/products/{id} substitui o valor; como o corpo é completo, omitir description ou enviar null remove a descrição. PATCH de estoque não a altera. Texto vazio ou acima do limite retorna 400 INVALID_REQUEST com fieldErrors; valor que não seja texto retorna 400 INVALID_REQUEST.
- GET /api/admin/products/export: somente ADMIN, sem parâmetros. Retorna 200 com Content-Type application/xml e Content-Disposition attachment; filename="catalog.xml". Inclui todos os produtos, ativos e inativos, por ID crescente. Caracteres que o XML 1.0 não representa são omitidos. Somente exportação local; não há importação nem envio a outro sistema.
- Formato: elemento raiz catalog com um elemento product por produto, atributo id e elementos sku, name, description, price, stockQuantity e active, nessa ordem. description é omitido quando ausente; price tem duas casas. Exemplo: <catalog><product id="1"><sku>MUG-001</sku><name>Caneca MES</name><price>39.90</price><stockQuantity>10</stockQuantity><active>true</active></product></catalog>.
- Autorização administrativa também nos serviços: criar, atualizar, definir estoque e exportar produtos, listar pedidos de todos os clientes e obter o resumo exigem o perfil ADMIN mesmo quando chamados fora das rotas HTTP. As respostas 401/403 das rotas não mudam.
- Identificação de requisições: as respostas de /api/** processadas após a autorização, com sucesso ou erro, trazem o cabeçalho X-Request-Id com um UUID gerado pelo servidor, diferente a cada requisição. Rejeições de autenticação, autorização por rota e CSRF ocorrem antes e não trazem o cabeçalho. O log registra método, caminho sem parâmetros, status, duração e o mesmo identificador; não registra usuário, credenciais ou corpo.
- Aceitação: criação, substituição e remoção da descrição, limites e tipos; exportação completa com texto especial, ordem, tipo de conteúdo e acesso restrito; serviços administrativos recusados sem ADMIN; identificadores presentes e distintos em respostas de sucesso e de erro.

## Consolidação — Fase 5

Autorizada pelo autor após 4979132. O contrato HTTP das Fases 1–4 é a referência; não será alterado para acomodar testes externos.

- evaluation/ é Maven independente, sem parent Boot, Spring, JPA, JDBC ou classes da aplicação. Testes usam JUnit 5, HttpClient Java 17 e JSON com BigDecimal, com versões fixadas.
- Preparação externa cria PostgreSQL 16 novo/isolado, instala V001–V004 e fixtures próprias, inicia o JAR e executa testes por HTTP. Sem endpoints especiais, mocks ou bypass de CSRF.
- Cenários: saúde/catálogo/paginação; autenticação/perfis/CSRF; administração/validações/SKU; valores/estoque/rollback; isolamento; preço histórico; cancelamento repetido/concorrente; última unidade; filtros/resumo/período.
- Concorrência externa sincroniza clientes e verifica respostas/estoque observáveis. A prova determinística de transações esperando locks continua nos testes internos; o avaliador externo não inspeciona mecanismos internos.
- Scripts PowerShell/Bash criam projeto Compose exclusivo a cada execução; encerram apenas seu processo e removem apenas seus recursos descartáveis. Não reinicializam o volume local em 5432. Logs, relatórios e identidade do JAR ficam em target/evaluation-runs/.
- Avaliador 1.0.0: registrar snapshot SHA256 dos insumos/especificação. Mudanças exigem revisão/registro, nunca relaxamento silencioso de assertions. Congelamento experimental definitivo depende da revisão do autor.
- Contar linhas físicas totais/não vazias por produção Java, testes internos, testes externos, configuração/infraestrutura e documentação. Comentários contam nas linhas não vazias; não chamar essa medida de SLOC ou perseguir 3 mil linhas.
- Código candidato da aplicação: 4979132, se inalterado na consolidação. Commit completo da Fase 5 só será identificado após o commit do autor. Não criar commit/tag ou iniciar Ark.
