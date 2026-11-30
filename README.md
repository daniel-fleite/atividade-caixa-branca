# Teste de caixa branca: autenticação com JDBC

Relatório técnico da atividade de caixa branca sobre um código Java legado. O trabalho cobre análise estática, grafos de fluxo de controle, complexidade ciclomática, caminhos básicos, testes e uma versão corrigida do código.

| Item | Conteúdo |
|---|---|
| Cenário | (1) Autenticação com JDBC, classe `AutenticacaoLegada` |
| Métodos com grafo | `abrirConexao()` e `autenticar(String usuario, String senha)` |
| Código original, sem alterações | [`original/AutenticacaoLegada.java`](original/AutenticacaoLegada.java) |
| Código revisado | [`revisado/`](revisado/) |
| Testes | [`testes/`](testes/), executados com `bash testes/executar_testes.sh` |
| Planilha da Etapa 1 | [`PLANO_DE_TESTE.xlsx`](PLANO_DE_TESTE.xlsx), aba CAIXA BRANCA (ESTÁTICO) do modelo da disciplina |
| Ambiente | OpenJDK 24.0.1 no macOS, sem bibliotecas externas e sem servidor de banco |

## Sumário

1. [Introdução e cenário](#1-introdução-e-cenário)
2. [Como executar](#2-como-executar)
3. [Análise estática (Etapa 1)](#3-análise-estática-etapa-1)
4. [Grafos de fluxo de controle e convenções](#4-grafos-de-fluxo-de-controle-e-convenções)
5. [Cálculo de V(G)](#5-cálculo-de-vg)
6. [Caminhos básicos independentes](#6-caminhos-básicos-independentes)
7. [Matriz de casos de teste e resultados](#7-matriz-de-casos-de-teste-e-resultados)
8. [Correções implementadas e comparação antes/depois](#8-correções-implementadas-e-comparação-antesdepois)
9. [Limitações](#9-limitações)
10. [Conclusão e referências](#10-conclusão-e-referências)

## 1. Introdução e cenário

A classe do cenário 1 faz três coisas:

- `abrirConexao()` (L11-20) abre uma conexão MySQL com `DriverManager` usando uma URL fixa no código;
- `autenticar(...)` (L22-37) monta o SQL concatenando usuário e senha, executa a consulta e, se vier alguma linha, grava `ultimoUsuario` e põe `autenticado = true`;
- `getUltimoUsuario()` (L39-41) devolve o último nome autenticado. Pela regra 3.2, métodos `get...` não precisam de grafo.

Os dois métodos principais dependem um do outro. `autenticar` chama `abrirConexao` na L23. Quando a conexão falha, `abrirConexao` cai no `catch` (caminho A-C2) e devolve `null`. Em seguida a L27 chama `conexao.createStatement()` sobre esse `null`, o `NullPointerException` resultante é engolido pelo `catch (Exception e)` da L33 e o método termina pelo caminho B-C3. Quem chamou recebe `false`, a mesma resposta de uma senha errada. Os casos CT-L06 e DF-L07 testam essa sequência.

Estrutura do repositório:

```
atividade-caixa-branca/
├── original/            # código-base sem alterações (AutenticacaoLegada.java)
├── revisado/            # versão corrigida e comentada + schema.sql
├── testes/
│   ├── comum/           # BancoFalso (dublê JDBC) e Executor (mini-framework de testes)
│   ├── legado/          # TestesLegado.java  (roda contra original/)
│   ├── revisado/        # TestesRevisado.java (roda contra revisado/)
│   └── executar_testes.sh
├── diagramas/           # grafos (.svg/.png) + fontes (gerar_diagramas.py, grafos.mmd)
├── evidencias/          # saídas reais dos testes
├── ferramentas/         # scripts que geram a planilha e o README
├── PLANO_DE_TESTE.xlsx  # modelo da disciplina; só a aba CAIXA BRANCA (ESTÁTICO) preenchida
└── README.md
```

## 2. Como executar

É preciso ter o JDK 17 ou mais novo (`java -version`). O projeto não usa Maven, Gradle, bibliotecas externas nem banco de dados.

```bash
git clone https://github.com/daniel-fleite/atividade-caixa-branca.git
cd atividade-caixa-branca
bash testes/executar_testes.sh
```

O script compila `original/` junto com os testes do legado em `build/legado`, sem modificar o código original. Depois compila `revisado/` com os testes da versão revisada em `build/revisado`. Por fim executa as duas suítes e grava as tabelas de resultado em `evidencias/saida_testes_legado.md` e `evidencias/saida_testes_revisado.md`.

Resultado esperado:

```
Suíte LEGADO   -> Total: 16 | Passou: 7  | Falhou: 9   (as 9 falhas são os testes DF-L*, que comprovam defeitos)
Suíte REVISADO -> Total: 24 | Passou: 24 | Falhou: 0
```

No Windows sem bash, os comandos do script podem ser rodados um a um:

```bash
javac -encoding UTF-8 -d build/legado original/*.java testes/comum/*.java testes/legado/*.java
java -cp build/legado TestesLegado
javac -encoding UTF-8 -d build/revisado revisado/*.java testes/comum/*.java testes/revisado/*.java
java -cp build/revisado TestesRevisado
```

A versão revisada também funciona com um MySQL de verdade, embora a atividade não exija isso. Para isso, crie a tabela de [`revisado/schema.sql`](revisado/schema.sql) e defina as variáveis `AUTH_DB_URL`, `AUTH_DB_USER` e `AUTH_DB_PASSWORD`. Com o driver MySQL no classpath, use `new AutenticacaoRevisada(FabricaConexaoJdbc.doAmbiente())`. Os hashes de senha são gerados com `HashSenha.gerar(senha)`.

### O que foi executado de fato

Os testes rodaram contra um banco falso em memória, [`testes/comum/BancoFalso.java`](testes/comum/BancoFalso.java), e não contra um MySQL. Na suíte do legado esse banco é registrado no `DriverManager` como driver de URLs `jdbc:mysql:`. Por isso o código de `original/` roda exatamente como foi entregue.

O banco falso entende o pedaço de SQL que a classe usa: `SELECT ... FROM usuarios WHERE ...` com `=`, `AND`, `OR`, literais entre aspas simples, parâmetros `?` e comentários `--`. Com isso a injeção de SQL acontece de verdade durante o teste, pela mesma precedência de operadores do MySQL. Ele também conta quantos `Connection`, `Statement` e `ResultSet` foram abertos e fechados, o que permite medir o vazamento de recursos. Na versão revisada o mesmo banco entra pela interface `FabricaConexao`.

## 3. Análise estática (Etapa 1)

A inspeção completa está em [`PLANO_DE_TESTE.xlsx`](PLANO_DE_TESTE.xlsx), que é o modelo fornecido na disciplina. Só a aba CAIXA BRANCA (ESTÁTICO) foi preenchida. As outras abas continuam como vieram.

A aba é um checklist. Os 8 itens que já estavam no modelo foram respondidos para este código, no lugar das linhas de exemplo da "CalculadoraDeJuros". Os itens 9 a 25 foram acrescentados para cobrir o que o enunciado pede: segurança, estado dos atributos, recursos, validação de entrada, condições de borda, retornos, responsabilidades e redundâncias.

As colunas do modelo (ID, ITEM, STATUS, ARTEFATO COM ERRO e CORREÇÕES A SEREM REALIZADAS) ficaram na mesma ordem. A coluna ARTEFATO COM ERRO traz o método, a linha e o trecho de código. À direita delas foram acrescentadas as colunas que o enunciado exige e o modelo não tinha: descrição da ocorrência, categoria, severidade, justificativa da severidade, risco e uma referência aos achados E01 a E22 desta seção e aos testes que comprovam cada um.

O STATUS responde à pergunta do item ao pé da letra. Linhas vermelhas são não conformidades e linhas azuis estão conformes.

A planilha e a tabela abaixo saem do mesmo arquivo, [`ferramentas/achados.py`](ferramentas/achados.py), e a planilha é gerada por [`ferramentas/preencher_planilha_modelo.py`](ferramentas/preencher_planilha_modelo.py).

Critério de severidade:

| Severidade | Quando se aplica |
|---|---|
| Crítica | a falha pode ser explorada ou compromete a autenticação diretamente |
| Alta | a falha é provável e tem impacto relevante |
| Média | o impacto é limitado ou depende de uma condição |
| Baixa | afeta manutenção ou boa prática |

| ID | Local | Ocorrência | Categoria | Severidade | Recomendação |
|---|---|---|---|---|---|
| E01 | abrirConexao / L14 | Credenciais do banco fixas (hard-coded) no código-fonte, em texto puro. | Segurança | **Crítica** | Ler URL/usuário/senha de variáveis de ambiente ou cofre de segredos; nunca versionar segredos. |
| E02 | abrirConexao / L14 | Aplicação conecta como root (superusuário). | Segurança | **Alta** | Usuário de aplicação com apenas SELECT em usuarios. |
| E03 | autenticar / L24-25 | SQL montado por concatenação de entrada do usuário (SQL injection). | Segurança | **Crítica** | Usar PreparedStatement com parâmetros (?). |
| E04 | autenticar / L25 | Senha comparada em texto puro no banco (implica armazenamento sem hash). | Segurança | **Alta** | Armazenar hash lento com salt (PBKDF2/bcrypt/Argon2) e comparar em tempo constante. |
| E05 | autenticar / L9, L31, L36 | Atributo autenticado nunca é reiniciado: após um login válido, toda chamada seguinte retorna true. | Falha lógica / Estado | **Crítica** | Reiniciar estado no início de cada tentativa ou usar variável local e retornar o resultado. |
| E06 | autenticar / L8, L30 | ultimoUsuario mantém o nome de um login anterior mesmo após falha. | Falha lógica / Estado | **Média** | Limpar o campo a cada tentativa. |
| E07 | abrirConexao / L16-18 | Captura vazia e genérica: falhas de conexão são silenciadas. | Tratamento de exceções | **Alta** | Capturar SQLException específica e relançar exceção de domínio com a causa. |
| E08 | abrirConexao / L19 | Retorna null em caso de falha, sem documentação. | Retornos / Contrato | **Alta** | Nunca retornar null: lançar exceção ou Optional; documentar no Javadoc. |
| E09 | autenticar / L33-35 | Captura vazia e genérica engole NPE, erro de sintaxe SQL e indisponibilidade do banco. | Tratamento de exceções | **Alta** | Capturar apenas SQLException e relançar; deixar erros de programação propagarem. |
| E10 | autenticar / L23, L27, L28 | Vazamento de recursos: nenhum close() nem try-with-resources. | Recursos externos | **Alta** | try-with-resources para Connection, PreparedStatement e ResultSet. |
| E11 | autenticar / L22 | Não há validação de null, vazio ou tamanho máximo. | Validação de entrada | **Média** | Validar null/branco/tamanho e lançar IllegalArgumentException. |
| E12 | autenticar / L24-25 | Entrada legítima com apóstrofo quebra o SQL e é tratada como 'senha errada'. | Falha lógica / Borda | **Média** | PreparedStatement (mesma correção de E03). |
| E13 | autenticar / L36 | Retorno boolean não diferencia 'credencial inválida' de 'erro do sistema'. | Retornos / Contrato | **Média** | Retornar false só para credencial inválida; exceção para falha técnica. |
| E14 | abrirConexao / L11; autenticar / L23 | Alto acoplamento: autenticação cria sua própria conexão via DriverManager; impossível injetar dublê. | Organização / Testabilidade | **Média** | Injetar uma FabricaConexao/DataSource pelo construtor. |
| E15 | classe / L7-9 | Classe acumula responsabilidades (conexão, acesso a dados, regra de negócio e estado de sessão). | Responsabilidades (SRP) | **Média** | Separar fábrica de conexão, hash de senha e serviço de autenticação. |
| E16 | classe / L8-9 | Estado mutável compartilhado e não sincronizado em objeto de serviço. | Concorrência / Estado | **Média** | Serviço sem estado: retornar um objeto de resultado; manter sessão fora do serviço. |
| E17 | classe / L6; métodos L11, L22, L39 | Sem Javadoc nos métodos: contrato (null, exceções, efeitos colaterais no estado) não documentado. | Documentação | **Baixa** | Javadoc com @return/@throws e efeitos colaterais. |
| E18 | abrirConexao / L12-15; autenticar / L27-28 | Nomenclatura aceitável, porém mistura português no domínio e string mágica "nome"; sem constantes para SQL. | Nomenclatura / Legibilidade | **Baixa** | Constante para o SQL; nomes consistentes. |
| E19 | autenticar / L29 | Aceita o primeiro registro sem garantir unicidade de usuario. | Falha lógica / Borda | **Baixa** | Garantir UNIQUE(usuario) no esquema. |
| E20 | autenticar / L22-37 | Ausência de registro de tentativas e de proteção contra força bruta. | Segurança / Boas práticas | **Média** | Registrar tentativas (sem senha) e limitar/atrasar tentativas por usuário/IP. |
| E21 | abrirConexao / L15 | Conexão nova por tentativa, sem pool nem timeout. | Recursos externos / Desempenho | **Baixa** | Usar DataSource com pool (ex.: HikariCP) e timeout. |
| E22 | autenticar / L22 | Senha trafega como String imutável (permanece na memória até o GC). | Segurança / Boas práticas | **Baixa** | Preferir char[] e limpá-lo após uso. |

### Discussão por tópico

**Documentação, nomenclatura, organização, legibilidade e responsabilidades.** A classe só tem um comentário de cabeçalho (L6). Nenhum método avisa que `abrirConexao` pode devolver `null` (L19) ou que `autenticar` altera um estado que fica guardado entre chamadas (L31). Os nomes são legíveis. O problema é que a mesma classe cuida da conexão (L11-20), do SQL, da regra de autenticação e do estado de sessão (L8-9). Achados E14, E15, E17 e E18.

**Validação de entrada, estado dos atributos, condições de borda e retornos.** `autenticar` aceita qualquer coisa. Com `null`, a concatenação escreve o texto `'null'` no SQL; o DF-L08 registrou `SELECT nome FROM usuarios WHERE usuario = 'null' AND senha = 'null'`. O atributo `autenticado` recebe `true` na L31 e nunca mais volta a `false`, então depois do primeiro login certo a mesma instância aceita qualquer senha (DF-L03). Um usuário legítimo com apóstrofo no nome, como `O'Brien`, quebra o SQL e nunca consegue entrar (DF-L09). Achados E05, E06, E08, E11, E12, E13 e E19.

**Recursos externos, fechamento de conexões e exceções.** `Connection`, `Statement` e `ResultSet` (L23, L27 e L28) nunca são fechados. Depois de 3 logins havia 9 recursos abertos (DF-L05). Os dois `catch (Exception e) { // Erro ignorado. }`, nas L16-18 e L33-35, engolem qualquer exceção, inclusive `NullPointerException`, que é erro de programação. Achados E07, E09, E10 e E21.

**Segurança, falhas lógicas, redundâncias e boas práticas.** O usuário `root` e a senha `123` estão escritos na URL (L14). O SQL concatenado permite injeção (L24-25), explorada nos testes DF-L01 e DF-L02. A senha é comparada em texto puro (L25). Não há limite de tentativas e o estado é compartilhado sem sincronização. Também há desperdício: cada login abre uma conexão nova, sem pool. Achados E01 a E04, E16, E20 e E22.

## 4. Grafos de fluxo de controle e convenções

Os grafos foram feitos sobre o código original, antes das correções, como pede a regra 3.1. O script [`diagramas/gerar_diagramas.py`](diagramas/gerar_diagramas.py) gera os SVGs, e [`diagramas/grafos.mmd`](diagramas/grafos.mmd) tem os mesmos grafos em Mermaid.

### Convenções

- Cada nó é um bloco básico, ou seja, uma sequência de comandos sem desvio. Há também um nó de entrada e um de saída. Declarações e atribuições ficam no mesmo nó dos comandos que vêm logo depois.
- O `return` tem nó próprio, ligado ao nó de saída, como pede a regra 3.3. Os métodos não têm `break`, laços nem `switch`.
- O trecho dentro do `try` que pode lançar exceção vira um nó com duas saídas: o fluxo normal e uma aresta excepcional, desenhada tracejada em vermelho, que vai até o nó do `catch`. Esse desvio conta como um ponto de decisão.
- Em `abrirConexao`, a aresta excepcional modelada é e3 (2→3). Ela representa qualquer exceção de `DriverManager.getConnection(url)`, que na prática é `SQLException`: falta de driver, servidor fora do ar ou credencial inválida.
- Em `autenticar`, a aresta excepcional é e3 (2→5). Ela representa exceções de `createStatement()` e `executeQuery()`. Pode ser `NullPointerException`, quando `abrirConexao` devolveu `null`, ou `SQLException`, por erro de sintaxe (um apóstrofo na entrada, por exemplo) ou falha do banco.
- `resultado.next()` (L29) e `resultado.getString("nome")` (L30) também podem lançar `SQLException`, que iria para o mesmo `catch`. Essas exceções ficaram fora do grafo porque o destino é o mesmo nó 5 e só aparecem com um driver defeituoso. Se fossem incluídas, haveria as arestas 3→5 e 4→5 e o V(G) de `autenticar` passaria a 5.
- A montagem da String nas L24-25 não lança exceção, porque concatenar `null` em Java produz o texto `"null"`.

### Grafo 1: `abrirConexao()`

![Grafo de fluxo de abrirConexao](diagramas/grafo_abrirConexao.png)

| Nó | Linhas | Conteúdo |
|---|---|---|
| 1 | L11-12 | entrada; `conexao = null` |
| 2 | L13-15 | `try`: monta `url`; `DriverManager.getConnection(url)` |
| 3 | L16-18 | `catch (Exception e)` vazio |
| 4 | L19 | `return conexao` |
| 5 | L20 | saída |

| Aresta | De → Para | Condição |
|---|---|---|
| e1 | 1 → 2 | sequencial |
| e2 | 2 → 4 | `getConnection` retornou normalmente |
| e3 | 2 → 3 | exceção lançada (excepcional) |
| e4 | 3 → 4 | fim do `catch` |
| e5 | 4 → 5 | `return` |

### Grafo 2: `autenticar(String usuario, String senha)`

![Grafo de fluxo de autenticar](diagramas/grafo_autenticar.png)

| Nó | Linhas | Conteúdo |
|---|---|---|
| 1 | L22-25 | entrada; `conexao = abrirConexao()`; monta `sql` |
| 2 | L26-28 | `try`: `createStatement()`; `executeQuery(sql)` |
| 3 | L29 | decisão `if (resultado.next())` |
| 4 | L30-31 | `ultimoUsuario = ...`; `autenticado = true` |
| 5 | L33-35 | `catch (Exception e)` vazio |
| 6 | L36 | `return autenticado` |
| 7 | L37 | saída |

| Aresta | De → Para | Condição |
|---|---|---|
| e1 | 1 → 2 | sequencial |
| e2 | 2 → 3 | consulta executada sem exceção |
| e3 | 2 → 5 | exceção, NPE ou SQLException (excepcional) |
| e4 | 3 → 4 | `next()` = true |
| e5 | 3 → 6 | `next()` = false |
| e6 | 4 → 6 | fim do `if` e do `try` |
| e7 | 5 → 6 | fim do `catch` |
| e8 | 6 → 7 | `return` |

## 5. Cálculo de V(G)

Fórmula: V(G) = E − N + 2P, com P = 1, porque cada método forma um único componente conexo.

| Método | N | E | P | V(G) = E − N + 2P | Por decisões (π + 1) | Por regiões |
|---|---|---|---|---|---|---|
| `abrirConexao()` | 5 | 5 | 1 | 5 − 5 + 2 = **2** | 1 decisão (desvio try→catch) + 1 = 2 | R1 (interna, 2-3-4) + R2 (externa) = 2 |
| `autenticar(...)` | 7 | 8 | 1 | 8 − 7 + 2 = **3** | 2 decisões (`if next()` e desvio try→catch) + 1 = 3 | R1 (3-4-6), R2 (2-3-6-5) e R3 (externa) = 3 |

As três contagens dão o mesmo valor em cada método, o que confere com os N e E do desenho.

Convenção para `switch`: os métodos não têm `switch`. Se tivessem, cada `case`, incluindo o `default`, geraria uma aresta, e um `switch` com *k* saídas somaria *k − 1* decisões.

Convenção para fluxos excepcionais: cada desvio try→catch modelado soma uma decisão, porque o fluxo realmente se divide entre o caminho normal e o de exceção. Sem essa convenção os valores seriam 1 e 2, e os caminhos pelos `catch` ficariam sem teste. Esses caminhos concentram boa parte dos defeitos.

## 6. Caminhos básicos independentes

Cada conjunto tem tantos caminhos quanto o V(G) do método. Cada caminho passa por pelo menos uma aresta que os anteriores não usaram, por isso são linearmente independentes. Como não há laços, não há iterações a considerar.

### `abrirConexao()`, V(G) = 2

| Caminho | Nós | Aresta nova | Condição de execução | Retorno | Testes |
|---|---|---|---|---|---|
| A-C1 | 1 → 2 → 4 → 5 | e2 | driver `jdbc:mysql` disponível e banco aceita a conexão | `Connection` válida | CT-L01 |
| A-C2 | 1 → 2 → 3 → 4 → 5 | e3, e4 | `getConnection` lança exceção (sem driver, banco fora, credencial errada) | `null`, sem aviso | CT-L02, DF-L07 |

### `autenticar(usuario, senha)`, V(G) = 3

| Caminho | Nós | Aresta nova | Condição de execução | Retorno | Testes |
|---|---|---|---|---|---|
| B-C1 | 1 → 2 → 3 → 4 → 6 → 7 | e4, e6 | conexão ok, SQL válido e a consulta devolve pelo menos uma linha (credencial certa ou injeção) | `true` | CT-L03, CT-L07, DF-L01, DF-L02 |
| B-C2 | 1 → 2 → 3 → 6 → 7 | e5 | conexão ok, SQL válido e nenhuma linha | o valor que `autenticado` já tinha: `false` num objeto novo, `true` se já houve login | CT-L04, CT-L05, DF-L03, DF-L04, DF-L08 |
| B-C3 | 1 → 2 → 5 → 6 → 7 | e3, e7 | exceção em `createStatement` ou `executeQuery`, por `conexao == null` (vindo de A-C2) ou erro de sintaxe | o valor que `autenticado` já tinha | CT-L06, DF-L07, DF-L09 |

O caminho composto A-C2 → B-C3 corresponde ao banco fora do ar: `abrirConexao` devolve `null`, a L27 lança NPE, o `catch` engole e o método retorna `false`. B-C2 e B-C3 devolvem o estado deixado pela chamada anterior em vez de um valor calculado agora. Por isso o defeito E05 só aparece numa sequência de duas chamadas, B-C1 seguida de B-C2.

### Caminhos que dependem de condições externas (item 2.6)

| Caminho ou exceção | Por que é difícil de induzir | Estratégia usada ou recomendada |
|---|---|---|
| A-C1 (conexão ok) | exige um MySQL rodando com `root/123` | fake: `BancoFalso.driver()` registrado no `DriverManager` para `jdbc:mysql:` |
| A-C2 (falha de conexão) | exige derrubar o servidor ou remover o driver | no legado, basta não registrar o driver (`No suitable driver`); no revisado, um stub de `FabricaConexao` que lança `SQLException("Connection refused")` |
| B-C3 por falha do banco (timeout, conexão perdida) | depende da rede ou do servidor | stub: `BancoFalso.falharAoConsultar = true` faz `executeQuery` lançar `SQLException` |
| B-C3 por erro de sintaxe | precisa de um parser SQL | o interpretador do `BancoFalso` lança `SQLException` quando um literal não fecha (`O'Brien`) |
| exceção em `next()` ou `getString()` (não modelada) | exige um driver defeituoso | mock com Mockito (`when(rs.next()).thenThrow(...)`) ou proxy dinâmico, como o do `BancoFalso` |
| vazamento de recursos | não aparece num teste funcional | spy: o `BancoFalso` conta as chamadas a `close()` de cada recurso |
| teste mais próximo do real | não se aplica | H2 em modo MySQL ou Testcontainers com MySQL. Não foram usados para manter o projeto sem dependências |

## 7. Matriz de casos de teste e resultados

Todos os casos se reproduzem com `bash testes/executar_testes.sh`. A saída completa está em [`evidencias/saida_testes_legado.md`](evidencias/saida_testes_legado.md), [`evidencias/saida_testes_revisado.md`](evidencias/saida_testes_revisado.md) e [`evidencias/terminal_execucao_completa.txt`](evidencias/terminal_execucao_completa.txt). O código de cada caso fica no `main` de [`TestesLegado.java`](testes/legado/TestesLegado.java) e de [`TestesRevisado.java`](testes/revisado/TestesRevisado.java), com o mesmo ID da tabela.

Salvo indicação em contrário, o banco falso começa com dois usuários fictícios: `ana` (senha `segredo1`, nome "Ana Souza") e `admin` (senha `Adm#2024`, nome "Administrador"). Na suíte revisada as senhas estão guardadas como hash PBKDF2, e há também o usuário `O'Brien` com senha `pw1`.

Os casos CT cobrem caminhos, com entradas normais e de limite. Os casos DF demonstram defeitos. Na suíte do legado, o resultado esperado de um DF-L é o comportamento correto e seguro, então ele falha de propósito e a falha é a evidência do defeito, como permite a regra 3.7. Cada DF-Ln tem um DF-Rn com o mesmo cenário na suíte revisada, e esse passa.

### 7.1 Suíte do código original (executada em 29/11/2026, OpenJDK 24.0.1)

| ID | Método | Caminho | Entrada | Pré-condição | Esperado | Observado | Situação | Evidência |
|---|---|---|---|---|---|---|---|---|
| CT-L01 | abrirConexao | A-C1 (1-2-4-5) | - | driver jdbc:mysql disponível | conexão != null | conexão != null | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| CT-L02 | abrirConexao | A-C2 (1-2-3-4-5) | - | nenhum driver/banco indisponível | null | null | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| CT-L03 | autenticar | B-C1 (1-2-3-4-6-7) | ana / segredo1 | usuário existe; objeto novo | true; ultimo=Ana Souza | true; ultimo=Ana Souza | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| CT-L04 | autenticar | B-C2 (1-2-3-6-7) | ana / errada | objeto novo (autenticado=false) | false | false | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| CT-L05 | autenticar | B-C2 (1-2-3-6-7) | "" / "" (limite: vazios) | objeto novo | false | false | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| CT-L06 | autenticar + abrirConexao | A-C2 -> B-C3 (1-2-5-6-7) | ana / segredo1 | banco indisponível (abrirConexao retorna null -> NPE engolida) | false | false | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| CT-L07 | autenticar | B-C1 (1-2-3-4-6-7) | admin / Adm#2024 | usuário existe | true; ultimo=Administrador | true; ultimo=Administrador | PASSOU | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L01 | autenticar | B-C1 | ana / ' OR '1'='1 | senha correta NÃO informada | false | true | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L02 | autenticar | B-C1 | admin' --  / qualquer | senha não informada | false | true | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L03 | autenticar | B-C1 depois B-C2 | 1º ana/segredo1; 2º ana/errada | mesma instância | 2ª chamada=false | 2ª chamada=true | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L04 | autenticar | B-C1 depois B-C2 | 1º ana/segredo1; 2º admin/errada | mesma instância | ultimo="" | ultimo="Ana Souza" | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L05 | autenticar + abrirConexao | B-C1, B-C2 | 3 tentativas | banco disponível | recursos não fechados=0 | recursos não fechados=9 | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L06 | abrirConexao | A-C1 | - | inspeção da URL usada | URL sem credenciais | URL contém user=root&password=*** | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L07 | autenticar + abrirConexao | A-C2 -> B-C3 | ana / segredo1 | banco indisponível | exceção: falha de infraestrutura sinalizada | retornou false silenciosamente | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L08 | autenticar | B-C2 | null / null | objeto novo | exceção: IllegalArgumentException | retornou false; SQL=SELECT nome FROM usuarios WHERE usuario = 'null' AND senha = 'null' | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |
| DF-L09 | autenticar | B-C3 (1-2-5-6-7) | O'Brien / pw1 | usuário O'Brien existe com senha pw1 | true | false | **FALHOU** | [legado/TestesLegado.java](testes/legado/TestesLegado.java) + [saída](evidencias/saida_testes_legado.md) |

**Total: 16 | Passou: 7 | Falhou: 9**

Por que cada DF-L falhou:

| ID | Explicação |
|---|---|
| DF-L01 | A senha `' OR '1'='1` vira `... AND senha = '' OR '1'='1'`. Como `AND` é avaliado antes de `OR`, a condição é sempre verdadeira e a consulta devolve linha. |
| DF-L02 | O usuário `admin' -- ` transforma o resto do SQL (`AND senha = ...`) em comentário, então só o nome do usuário é conferido. |
| DF-L03 | `autenticado` ficou `true` desde o primeiro login e o caminho B-C2 não mexe nele (E05). |
| DF-L04 | `ultimoUsuario` não é limpo quando o login falha (E06). |
| DF-L05 | Cada chamada deixa aberta uma Connection, um Statement e um ResultSet. Em 3 chamadas são 9 recursos (E10). |
| DF-L06 | A URL usada contém `user=root&password=...` (E01). |
| DF-L07 | Caminho A-C2 → B-C3: o NPE é engolido e o método retorna `false`, como se a senha estivesse errada (E07, E09). |
| DF-L08 | `null` vira o literal `'null'` no SQL porque não há validação (E11). |
| DF-L09 | O apóstrofo fecha o literal antes da hora, o SQL fica inválido, o `catch` engole o `SQLException` e um usuário legítimo recebe `false` (E12). |

### 7.2 Suíte da versão revisada

| ID | Método | Caminho | Entrada | Pré-condição | Esperado | Observado | Situação | Evidência |
|---|---|---|---|---|---|---|---|---|
| CT-R01 | abrirConexao | A'-C1 | - | fábrica disponível | conexão != null | conexão != null | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R02 | abrirConexao | A'-C2 | - | fábrica lança SQLException | exceção: FalhaAcessoDadosException | exceção: FalhaAcessoDadosException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R03 | autenticar | B'-C1 | ana / segredo1 | usuário existe | true; ultimo=Ana Souza | true; ultimo=Ana Souza | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R04 | autenticar | B'-C2 (hash não confere) | ana / errada | usuário existe | false | false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R05 | autenticar | B'-C3 (sem linha) | joao / x | usuário não existe | false | false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R06 | autenticar | B'-C4 (SQLException) | ana / segredo1 | consulta falha no banco | exceção: FalhaAcessoDadosException | exceção: FalhaAcessoDadosException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R07 | autenticar + abrirConexao | A'-C2 -> B' | ana / segredo1 | banco indisponível | exceção: FalhaAcessoDadosException | exceção: FalhaAcessoDadosException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R08 | autenticar (validação) | V-C2 | null / x | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R09 | autenticar (validação) | V-C3 | ana / "   " | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R10 | autenticar (limite) | V-C4 | usuario com 129 chars | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R11 | autenticar (limite) | V-C1 + B'-C3 | usuario com 128 chars | - | false | false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R12 | autenticar | B'-C2 | ana / hash corrompido no banco | senha_hash inválido | false | false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R01 | autenticar | B'-C2 | ana / ' OR '1'='1 | - | false | false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R02 | autenticar | B'-C3 | admin' --  / qualquer | - | false | false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R03 | autenticar | B'-C1 depois B'-C2 | 1º ana/segredo1; 2º ana/errada | mesma instância | 2ª chamada=false | 2ª chamada=false | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R04 | autenticar | B'-C1 depois B'-C2 | 1º ana/segredo1; 2º admin/errada | mesma instância | ultimo="" | ultimo="" | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R05 | autenticar | B'-C1, C2, C3, C4 | 4 tentativas (inclui falha SQL) | - | recursos não fechados=0 | recursos não fechados=0 | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R15 | autenticar | B'-C3 | admin' --  / x | inspeção do SQL enviado | SQL usa parâmetro ? | SQL usa parâmetro ? | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R06 | FabricaConexaoJdbc | - | - | varredura de revisado/*.java | nenhuma credencial no código | nenhuma credencial no código | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R08 | autenticar | V-C2 | null / null | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R07 | autenticar + abrirConexao | A'-C2 -> B' | ana / segredo1 | banco indisponível | causa preservada: Connection refused | causa preservada: Connection refused | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| DF-R09 | autenticar | B'-C1 | O'Brien / pw1 | usuário com apóstrofo existe | true | true | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R13 | HashSenha | - | mesma senha 2x | - | hashes diferentes (salt) | hashes diferentes (salt) | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |
| CT-R14 | FabricaConexaoJdbc | - | url null | variável de ambiente ausente | exceção: NullPointerException | exceção: NullPointerException | PASSOU | [revisado/TestesRevisado.java](testes/revisado/TestesRevisado.java) + [saída](evidencias/saida_testes_revisado.md) |

**Total: 24 | Passou: 24 | Falhou: 0**

Na coluna "Caminho", A'-C1 e A'-C2 são caminhos de `abrirConexao`, B'-C1 a B'-C4 são de `autenticar` e V-C1 a V-C4 são de `exigirPreenchido`. Todos estão descritos na seção 8.2.

## 8. Correções implementadas e comparação antes/depois

### 8.1 O que mudou

| Achado | Problema no original | Correção em `revisado/` | Teste que comprova |
|---|---|---|---|
| E01, E02 | usuário e senha `root/123` na URL | `FabricaConexaoJdbc.doAmbiente()` lê `AUTH_DB_URL`, `AUTH_DB_USER` e `AUTH_DB_PASSWORD`; `schema.sql` sugere um usuário só com `SELECT` | DF-R06, CT-R14 |
| E03, E12 | SQL montado por concatenação | `PreparedStatement` com `?` e `setString` | DF-R01, DF-R02, DF-R09, CT-R15 |
| E04 | senha comparada em texto puro | `HashSenha` usa PBKDF2-HMAC-SHA256 com salt aleatório de 16 bytes e 210.000 iterações, e compara em tempo constante | CT-R03, CT-R04, CT-R12, CT-R13 |
| E05, E06 | estado guardado entre chamadas | `autenticado = false` e `ultimoUsuario = ""` no início de cada tentativa | DF-R03, DF-R04 |
| E07, E08, E09, E13 | `catch` vazio, retorno `null` e falha técnica tratada como senha errada | captura apenas `SQLException` e relança `FalhaAcessoDadosException` com a causa; `abrirConexao` nunca devolve `null` | CT-R02, CT-R06, CT-R07, DF-R07 |
| E10 | recursos nunca fechados | `try-with-resources` para `Connection`, `PreparedStatement` e `ResultSet`, que fecha também quando há exceção | DF-R05 |
| E11 | nenhuma validação de entrada | `exigirPreenchido` recusa valor nulo, em branco ou com mais de 128 caracteres, lançando `IllegalArgumentException` | CT-R08 a CT-R11, DF-R08 |
| E14, E15 | acoplamento com `DriverManager` e classe que faz tudo | interface `FabricaConexao` recebida no construtor; hash e conexão em classes próprias | todos os testes do revisado usam o dublê injetado |
| E17, E18 | sem documentação e SQL como string solta | Javadoc com `@return` e `@throws`; constante `SQL_BUSCA_USUARIO` | inspeção do código |
| E21 | sem timeout | `DriverManager.setLoginTimeout(5)` | inspeção do código |

Nenhum erro foi escondido com captura vazia, conforme a regra 3.2 da Etapa 3. O único `catch` que devolve `false` fica em `HashSenha.verificar`: se o hash guardado no banco estiver malformado, a senha simplesmente não confere. O caso CT-R12 testa essa situação.

### 8.2 V(G) da versão revisada

`abrirConexao()` revisado tem quatro nós: entrada (1), `return fabrica.abrir()` (2), `catch SQLException` com `throw` (3) e saída (4). As arestas são 1→2, 2→4, 2→3 (excepcional) e 3→4. Com N = 4 e E = 4, V(G) = 4 − 4 + 2 = 2, o mesmo do original. A diferença é que o caminho de exceção agora avisa quem chamou em vez de devolver `null`.

`autenticar()` revisado tem sete nós:

1. reinicia o estado, valida a entrada, abre a conexão, prepara e executa a consulta (dentro do `try`);
2. `resultado.next()`;
3. `HashSenha.verificar(...)`;
4. grava o estado;
5. `catch SQLException` com `throw`;
6. `return`;
7. saída.

As arestas são 1→2, 1→5 (excepcional), 2→3, 2→6, 3→4, 3→6, 4→6, 5→7 e 6→7. Com N = 7 e E = 9, V(G) = 9 − 7 + 2 = 4. Pela contagem de decisões (`next`, `verificar` e o desvio para o `catch`) também dá 3 + 1 = 4.

| Caminho | Nós | Condição |
|---|---|---|
| B'-C1 | 1-2-3-4-6-7 | usuário existe e o hash confere, retorna `true` |
| B'-C2 | 1-2-3-6-7 | usuário existe e o hash não confere, retorna `false` |
| B'-C3 | 1-2-6-7 | usuário não existe, retorna `false` |
| B'-C4 | 1-5-7 | `SQLException`, lança `FalhaAcessoDadosException` |

`exigirPreenchido()` é um método auxiliar novo com três decisões (`valor == null`, `isBlank()` e `length() > 128`), então V(G) = 4. Os caminhos são V-C1 (valor válido), V-C2 (nulo), V-C3 (em branco) e V-C4 (longo demais). As exceções de validação saem de `autenticar` sem passar por nenhum `catch`. Pela mesma convenção usada no original, só os desvios para `catch` dentro do método viram arestas, por isso elas não aparecem no grafo de `autenticar` e são cobertas pelos caminhos V-C2 a V-C4.

### 8.3 Comparação

| Critério | Original | Revisado |
|---|---|---|
| Segurança | injeção de SQL explorável (dois vetores comprovados), senha em texto puro, credenciais de `root` no código e login aceito por estado antigo | consulta parametrizada, hash PBKDF2 com salt, segredos fora do código e estado reiniciado; os quatro ataques testados deixam de funcionar (DF-R01 a DF-R04) |
| Confiabilidade | três recursos vazados por chamada; nomes com apóstrofo quebram o login | nenhum recurso vazado, mesmo no caminho de exceção (DF-R05); `O'Brien` entra normalmente (DF-R09) |
| Tratamento de erros | dois `catch (Exception)` vazios, `null` como sinal de erro e falha técnica igual a senha errada | exceção própria que preserva a causa (DF-R07); `false` só para credencial inválida |
| Legibilidade e manutenção | sem Javadoc, uma classe com quatro responsabilidades, impossível testar sem banco | Javadoc, constantes e quatro classes pequenas com a dependência injetável |
| Testabilidade | só testável trocando o driver no `DriverManager` | dublê passado pelo construtor |
| V(G) | `abrirConexao` = 2 e `autenticar` = 3, total 5 | `abrirConexao` = 2, `autenticar` = 4 e `exigirPreenchido` = 4, total 10 |

O V(G) de `autenticar` subiu de 3 para 4 porque a conferência da senha saiu do SQL e passou para o código, em `HashSenha.verificar`. A validação de entrada foi separada em `exigirPreenchido` para o método principal não crescer mais. As decisões novas são exatamente as verificações que faltavam no original, e cada uma tem um caso de teste. O enunciado já previa essa possibilidade: o código melhorou sem que o V(G) diminuísse. O número mínimo de testes pelos caminhos básicos passou de 5 para 10, e todos eles podem ser induzidos com o dublê, sem banco real.

## 9. Limitações

- Nenhum MySQL real foi usado. O `BancoFalso` interpreta só a parte do SQL que a classe usa e não reproduz tipos de dados, concorrência ou *collation*. O MySQL, por exemplo, compara texto sem diferenciar maiúsculas por padrão. A precedência entre `AND` e `OR` e o comentário `--`, que são o que a injeção explora, funcionam como no MySQL.
- As exceções de `next()` e `getString()` (L29-30) não viraram arestas próprias, pelos motivos da seção 4. Com elas, o V(G) de `autenticar` seria 5.
- A versão revisada manteve os atributos `autenticado` e `ultimoUsuario` para não mudar a API (`getUltimoUsuario()` continua existindo). Por isso ela não é segura se uma mesma instância for usada por várias threads (E16). O ideal seria um serviço sem estado que devolvesse um objeto com o resultado.
- Ficaram fora, por não fazerem parte dos dois métodos analisados: limite de tentativas contra força bruta e log de auditoria (E20), pool de conexões (E21) e senha como `char[]` (E22).
- Quando o usuário não existe, o hash não é calculado e a resposta sai mais rápido. Em teoria, medindo o tempo, dá para descobrir quais usuários existem. Calcular um hash falso nesse caso resolveria.
- Os testes usam um executor próprio, [`testes/comum/Executor.java`](testes/comum/Executor.java), no lugar do JUnit, para o projeto não depender de bibliotecas baixadas. Cada teste compara o resultado observado, em texto, com o esperado.
- O checklist do modelo da planilha não tinha colunas para categoria, severidade e risco. Essas colunas foram acrescentadas à direita das originais, sem mudar a ordem das que já existiam.
- A senha `123` que aparece em `original/` faz parte do código legado fornecido. Ela é o defeito E01 e não é uma credencial real.

## 10. Conclusão e referências

Os dois métodos são curtos, com V(G) de 2 e 3, mas a análise encontrou quatro falhas críticas: credenciais no código, injeção de SQL, login aceito por causa de um estado antigo e, junto com elas, senha guardada em texto puro. Cada falha tem um teste que falha no original e passa na versão revisada. A maior parte dos defeitos de confiabilidade apareceu nos caminhos dos `catch` (A-C2 e B-C3) e na chamada de `abrirConexao` por `autenticar`, que só entraram na análise porque os desvios para `catch` foram modelados no grafo.

Referências:

- McCABE, T. J. A Complexity Measure. *IEEE Transactions on Software Engineering*, SE-2(4), 1976.
- PRESSMAN, R. S.; MAXIM, B. R. *Engenharia de Software: uma abordagem profissional*. 8. ed. AMGH, 2016. Capítulo sobre teste de caixa branca e caminho básico.
- OWASP. *SQL Injection Prevention Cheat Sheet* e *Password Storage Cheat Sheet*. https://cheatsheetseries.owasp.org/
- Oracle. *The Java Tutorials*: "The try-with-resources Statement" e "Using Prepared Statements".
- MITRE CWE-89 (SQL Injection), CWE-798 (Hard-coded Credentials), CWE-256 (Plaintext Storage of a Password), CWE-390 e CWE-1069 (Empty catch), CWE-772 (Missing Release of Resource).
