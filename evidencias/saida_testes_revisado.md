## Suíte REVISADO (revisado/AutenticacaoRevisada.java)

| ID | Método | Caminho | Entrada | Pré-condição | Esperado | Observado | Situação |
|---|---|---|---|---|---|---|---|
| CT-R01 | abrirConexao | A'-C1 | - | fábrica disponível | conexão != null | conexão != null | PASSOU |
| CT-R02 | abrirConexao | A'-C2 | - | fábrica lança SQLException | exceção: FalhaAcessoDadosException | exceção: FalhaAcessoDadosException | PASSOU |
| CT-R03 | autenticar | B'-C1 | ana / segredo1 | usuário existe | true; ultimo=Ana Souza | true; ultimo=Ana Souza | PASSOU |
| CT-R04 | autenticar | B'-C2 (hash não confere) | ana / errada | usuário existe | false | false | PASSOU |
| CT-R05 | autenticar | B'-C3 (sem linha) | joao / x | usuário não existe | false | false | PASSOU |
| CT-R06 | autenticar | B'-C4 (SQLException) | ana / segredo1 | consulta falha no banco | exceção: FalhaAcessoDadosException | exceção: FalhaAcessoDadosException | PASSOU |
| CT-R07 | autenticar + abrirConexao | A'-C2 -> B' | ana / segredo1 | banco indisponível | exceção: FalhaAcessoDadosException | exceção: FalhaAcessoDadosException | PASSOU |
| CT-R08 | autenticar (validação) | V-C2 | null / x | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU |
| CT-R09 | autenticar (validação) | V-C3 | ana / "   " | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU |
| CT-R10 | autenticar (limite) | V-C4 | usuario com 129 chars | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU |
| CT-R11 | autenticar (limite) | V-C1 + B'-C3 | usuario com 128 chars | - | false | false | PASSOU |
| CT-R12 | autenticar | B'-C2 | ana / hash corrompido no banco | senha_hash inválido | false | false | PASSOU |
| DF-R01 | autenticar | B'-C2 | ana / ' OR '1'='1 | - | false | false | PASSOU |
| DF-R02 | autenticar | B'-C3 | admin' --  / qualquer | - | false | false | PASSOU |
| DF-R03 | autenticar | B'-C1 depois B'-C2 | 1º ana/segredo1; 2º ana/errada | mesma instância | 2ª chamada=false | 2ª chamada=false | PASSOU |
| DF-R04 | autenticar | B'-C1 depois B'-C2 | 1º ana/segredo1; 2º admin/errada | mesma instância | ultimo="" | ultimo="" | PASSOU |
| DF-R05 | autenticar | B'-C1, C2, C3, C4 | 4 tentativas (inclui falha SQL) | - | recursos não fechados=0 | recursos não fechados=0 | PASSOU |
| CT-R15 | autenticar | B'-C3 | admin' --  / x | inspeção do SQL enviado | SQL usa parâmetro ? | SQL usa parâmetro ? | PASSOU |
| DF-R06 | FabricaConexaoJdbc | - | - | varredura de revisado/*.java | nenhuma credencial no código | nenhuma credencial no código | PASSOU |
| DF-R08 | autenticar | V-C2 | null / null | - | exceção: IllegalArgumentException | exceção: IllegalArgumentException | PASSOU |
| DF-R07 | autenticar + abrirConexao | A'-C2 -> B' | ana / segredo1 | banco indisponível | causa preservada: Connection refused | causa preservada: Connection refused | PASSOU |
| DF-R09 | autenticar | B'-C1 | O'Brien / pw1 | usuário com apóstrofo existe | true | true | PASSOU |
| CT-R13 | HashSenha | - | mesma senha 2x | - | hashes diferentes (salt) | hashes diferentes (salt) | PASSOU |
| CT-R14 | FabricaConexaoJdbc | - | url null | variável de ambiente ausente | exceção: NullPointerException | exceção: NullPointerException | PASSOU |

Total: 24 | Passou: 24 | Falhou: 0

