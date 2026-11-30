## Suíte LEGADO (original/AutenticacaoLegada.java)

| ID | Método | Caminho | Entrada | Pré-condição | Esperado | Observado | Situação |
|---|---|---|---|---|---|---|---|
| CT-L01 | abrirConexao | A-C1 (1-2-4-5) | - | driver jdbc:mysql disponível | conexão != null | conexão != null | PASSOU |
| CT-L02 | abrirConexao | A-C2 (1-2-3-4-5) | - | nenhum driver/banco indisponível | null | null | PASSOU |
| CT-L03 | autenticar | B-C1 (1-2-3-4-6-7) | ana / segredo1 | usuário existe; objeto novo | true; ultimo=Ana Souza | true; ultimo=Ana Souza | PASSOU |
| CT-L04 | autenticar | B-C2 (1-2-3-6-7) | ana / errada | objeto novo (autenticado=false) | false | false | PASSOU |
| CT-L05 | autenticar | B-C2 (1-2-3-6-7) | "" / "" (limite: vazios) | objeto novo | false | false | PASSOU |
| CT-L06 | autenticar + abrirConexao | A-C2 -> B-C3 (1-2-5-6-7) | ana / segredo1 | banco indisponível (abrirConexao retorna null -> NPE engolida) | false | false | PASSOU |
| CT-L07 | autenticar | B-C1 (1-2-3-4-6-7) | admin / Adm#2024 | usuário existe | true; ultimo=Administrador | true; ultimo=Administrador | PASSOU |
| DF-L01 | autenticar | B-C1 | ana / ' OR '1'='1 | senha correta NÃO informada | false | true | **FALHOU** |
| DF-L02 | autenticar | B-C1 | admin' --  / qualquer | senha não informada | false | true | **FALHOU** |
| DF-L03 | autenticar | B-C1 depois B-C2 | 1º ana/segredo1; 2º ana/errada | mesma instância | 2ª chamada=false | 2ª chamada=true | **FALHOU** |
| DF-L04 | autenticar | B-C1 depois B-C2 | 1º ana/segredo1; 2º admin/errada | mesma instância | ultimo="" | ultimo="Ana Souza" | **FALHOU** |
| DF-L05 | autenticar + abrirConexao | B-C1, B-C2 | 3 tentativas | banco disponível | recursos não fechados=0 | recursos não fechados=9 | **FALHOU** |
| DF-L06 | abrirConexao | A-C1 | - | inspeção da URL usada | URL sem credenciais | URL contém user=root&password=*** | **FALHOU** |
| DF-L07 | autenticar + abrirConexao | A-C2 -> B-C3 | ana / segredo1 | banco indisponível | exceção: falha de infraestrutura sinalizada | retornou false silenciosamente | **FALHOU** |
| DF-L08 | autenticar | B-C2 | null / null | objeto novo | exceção: IllegalArgumentException | retornou false; SQL=SELECT nome FROM usuarios WHERE usuario = 'null' AND senha = 'null' | **FALHOU** |
| DF-L09 | autenticar | B-C3 (1-2-5-6-7) | O'Brien / pw1 | usuário O'Brien existe com senha pw1 | true | false | **FALHOU** |

Total: 16 | Passou: 7 | Falhou: 9

Observação: no legado, falhas em DF-* são ESPERADAS (comprovam defeitos). Falhas em CT-*: verificar a tabela acima.
