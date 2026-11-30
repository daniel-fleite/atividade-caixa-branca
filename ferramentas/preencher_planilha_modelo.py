"""Preenche a aba 'CAIXA BRANCA (ESTÁTICO)' do modelo oficial PLANO DE TESTE.xlsx.
Mantém todas as outras abas e partes do arquivo byte a byte; só substitui a planilha da aba.
Uso: python3 ferramentas/preencher_planilha_modelo.py "<modelo.xlsx>" PLANO_DE_TESTE.xlsx
"""
import math, os, re, sys, zipfile
from xml.sax.saxutils import escape
sys.path.insert(0, os.path.dirname(__file__))
from achados import ACHADOS

A = {a[0]: a for a in ACHADOS}  # id -> (id, local, trecho, descricao, categoria, sev, justif, risco, recom, status_rev)

PROJETO = "Cenário 1: Autenticação com JDBC (classe AutenticacaoLegada.java, código original)"
REVISOR = "Daniel Leite"
DATA = "29/11/2026"

def achado(item, aid, status="NÃO", refs=""):
    a = A[aid]
    return dict(item=item, status=status, ok=False, artefato=f"{a[1]}\n{a[2]}", correcao=a[8],
                desc=a[3], cat=a[4], sev=a[5], just=a[6], risco=a[7], ref=f"{aid}" + (f" / {refs}" if refs else ""))

def conforme(item, status, desc, cat, artefato="-", correcao="-", sev="-", just="-", risco="-", ref="-"):
    return dict(item=item, status=status, ok=True, artefato=artefato, correcao=correcao, desc=desc,
                cat=cat, sev=sev, just=just, risco=risco, ref=ref)

ITENS = [
    # ---- itens do modelo (respondidos para este código)
    achado("O código está documentado conforme os padrões da empresa?", "E17"),
    conforme("Os arquivos e classes estão com a nomenclatura significativa?", "SIM",
             "AutenticacaoLegada.java / class AutenticacaoLegada (L7) e os métodos abrirConexao(), autenticar(), "
             "getUltimoUsuario() descrevem claramente seu propósito. (O problema da classe é de responsabilidade, ver item 20.)",
             "Nomenclatura"),
    conforme("As variáveis e as constantes estão com nomenclatura significativa?", "SIM",
             "Variáveis conexao, sql, comando, resultado, ultimoUsuario e autenticado são significativas. "
             "Ressalva (baixa): não há constantes; o SQL e a coluna \"nome\" são strings literais (\"mágicas\").",
             "Nomenclatura / Legibilidade",
             artefato=f"{A['E18'][1]}\n{A['E18'][2]}", correcao=A["E18"][8], sev="Baixa",
             just=A["E18"][6], risco=A["E18"][7], ref="E18"),
    conforme("Existe algum loop sem condição de parada?", "NÃO",
             "Não há for/while/do-while nos métodos analisados. resultado.next() é chamado uma única vez dentro de "
             "um if (L29), não em laço.", "Fluxo de controle"),
    dict(item="Existe algum NullPointer não tratado?", status="SIM", ok=False,
         artefato="autenticar() / L23 e L27\nconexao = abrirConexao(); ... conexao.createStatement();",
         correcao="abrirConexao() não deve retornar null: lançar exceção específica com a causa. "
                  "Não usar catch genérico para 'absorver' NullPointerException.",
         desc="Se abrirConexao() falhar ela retorna null (L19) e a L27 dispara NullPointerException. A NPE não é tratada: "
              "apenas é engolida pelo catch (Exception e) vazio da L33, que mascara a falha e retorna false.",
         cat="Tratamento de exceções / Retornos", sev="Alta",
         just="Ocorre sempre que o banco está indisponível; erro de programação fica invisível.",
         risco="Banco fora do ar aparece ao usuário como 'senha incorreta'; nada é registrado.",
         ref="E08 / CT-L06, DF-L07"),
    conforme("Existe alguma variável não inicializada?", "NÃO",
             "conexao é inicializada com null (L12); atributos com \"\" e false (L8-9); url, sql, comando e resultado "
             "são atribuídos na declaração. Observação: a inicialização com null em L12 é a origem do item 5.",
             "Estado / Inicialização"),
    achado("O código obedece a arquitetura definida para o sistema?", "E14"),
    dict(item="Foi realizado o tratamento de exceções?", status="NÃO", ok=False,
         artefato="abrirConexao() / L16-18 e autenticar() / L33-35\ncatch (Exception e) { // Erro ignorado. }",
         correcao="Capturar apenas SQLException, relançar exceção de domínio preservando a causa (e registrar log); "
                  "deixar erros de programação (NPE) propagarem.",
         desc="Os dois métodos usam catch genérico (Exception) e vazio: falhas de conexão, de sintaxe SQL e NPE são "
              "silenciadas.", cat="Tratamento de exceções", sev="Alta",
         just=A["E09"][6], risco=A["E07"][7] + " " + A["E09"][7], ref="E07, E09 / CT-L02, CT-L06, DF-L07"),
    # ---- itens acrescentados para cobrir o que o enunciado exige
    achado("As credenciais de acesso ao banco estão fora do código-fonte?", "E01", refs="DF-L06"),
    achado("O acesso ao banco segue o princípio do menor privilégio?", "E02"),
    achado("As consultas SQL são parametrizadas (protegidas contra SQL injection)?", "E03", refs="DF-L01, DF-L02"),
    achado("As senhas são armazenadas/comparadas usando hash seguro?", "E04"),
    achado("O estado de autenticação é reiniciado a cada nova tentativa?", "E05", refs="DF-L03"),
    achado("O atributo ultimoUsuario reflete apenas a tentativa atual?", "E06", refs="DF-L04"),
    achado("Os métodos retornam valores válidos (sem usar null para sinalizar erro)?", "E08", refs="CT-L02"),
    achado("Conexões, Statements e ResultSets são fechados após o uso?", "E10", refs="DF-L05"),
    achado("Os parâmetros de entrada são validados (null, vazio, tamanho)?", "E11", refs="DF-L08"),
    achado("As condições de borda (ex.: caracteres especiais na entrada) são tratadas?", "E12", refs="DF-L09"),
    achado("O retorno diferencia 'credencial inválida' de 'falha do sistema'?", "E13", refs="DF-L07"),
    achado("A classe possui uma única responsabilidade?", "E15"),
    achado("O código é seguro para uso concorrente (estado compartilhado)?", "E16"),
    achado("A consulta garante que o usuário é único?", "E19"),
    achado("Há registro (log) de tentativas e proteção contra força bruta?", "E20"),
    achado("O código evita redundâncias (reaproveita conexões, usa timeout)?", "E21"),
    achado("Dados sensíveis (senha) são tratados com cuidado em memória?", "E22"),
]

CABECALHO = ["ID", "ITEM", "STATUS", "ARTEFATO COM ERRO", "CORREÇÕES A SEREM REALIZADAS",
             "DESCRIÇÃO DA OCORRÊNCIA", "CATEGORIA", "SEVERIDADE", "JUSTIFICATIVA DA SEVERIDADE",
             "RISCO / CONSEQUÊNCIA", "REF. (README / TESTES)"]
LARG = [5, 38, 10, 36, 40, 46, 20, 12, 40, 40, 18]

def c(ref, txt, s):
    return f'<c r="{ref}" s="{s}" t="inlineStr"><is><t xml:space="preserve">{escape(txt)}</t></is></c>'

def n(ref, v, s):
    return f'<c r="{ref}" s="{s}"><v>{v}</v></c>'

def altura(valores):
    linhas = 1
    for txt, w in zip(valores, LARG):
        l = sum(max(1, math.ceil(len(p) / (w * 1.05))) for p in str(txt).split("\n"))
        linhas = max(linhas, l)
    return max(30, round(linhas * 15 + 6, 1))

COLS = "ABCDEFGHIJK"
def montar_sheet(original):
    rows = []
    rows.append('<row r="1" spans="1:11" ht="23.4" thickBot="1"><c r="A1" s="16" t="s"><v>0</v></c><c r="B1" s="17"/><c r="C1" s="18"/>'
                + c("D1", PROJETO, 19) + '<c r="E1" s="20"/></row>')
    rows.append('<row r="2" spans="1:11" ht="24" thickTop="1" thickBot="1"><c r="A2" s="21" t="s"><v>1</v></c><c r="B2" s="22"/><c r="C2" s="23"/>'
                + c("D2", REVISOR, 24) + '<c r="E2" s="25"/></row>')
    rows.append('<row r="3" spans="1:11" ht="15" thickBot="1"><c r="A3" s="26" t="s"><v>2</v></c><c r="B3" s="27"/><c r="C3" s="28"/>'
                + c("D3", DATA, 26) + '<c r="E3" s="28"/></row>')
    rows.append('<row r="4" spans="1:11" ht="30" customHeight="1" thickBot="1">'
                + "".join(c(f"{COLS[i]}4", h, 1 if i == 0 else 2) for i, h in enumerate(CABECALHO)) + "</row>")
    for k, it in enumerate(ITENS, start=1):
        r = k + 4
        txt, cen = (5, 6) if it["ok"] else (3, 4)
        vals = [str(k), it["item"], it["status"], it["artefato"], it["correcao"], it["desc"], it["cat"],
                it["sev"], it["just"], it["risco"], it["ref"]]
        cells = [n(f"A{r}", k, txt)]
        for i, v in enumerate(vals[1:], start=1):
            cells.append(c(f"{COLS[i]}{r}", v, cen if i in (2, 7) else txt))
        rows.append(f'<row r="{r}" spans="1:11" ht="{altura(vals)}" customHeight="1" thickBot="1">' + "".join(cells) + "</row>")
    ult = 4 + len(ITENS)
    leg = ult + 2
    rows.append(f'<row r="{leg}" spans="1:11" ht="45" customHeight="1">' + c(f"A{leg}",
        "Legenda: o STATUS responde literalmente à pergunta do ITEM. Linhas em VERMELHO = não conformidade encontrada; "
        "linhas em AZUL = conforme (sem ocorrência ou apenas ressalva). Linhas (L) referem-se a original/AutenticacaoLegada.java. "
        "Severidade: Crítica = explorável/compromete a autenticação; Alta = falha provável com impacto relevante; "
        "Média = impacto limitado ou condicional; Baixa = manutenção/boa prática. A coluna REF. liga cada item aos achados "
        "E01 a E22 do README e aos testes que o comprovam.", 33) + "</row>")
    cols = "".join(f'<col min="{i+1}" max="{i+1}" width="{w}" customWidth="1"/>' for i, w in enumerate(LARG))
    merges = ['A1:C1', 'D1:E1', 'A2:C2', 'D2:E2', 'A3:C3', 'D3:E3', f'A{leg}:K{leg}']
    s = original
    s = re.sub(r'<dimension ref="[^"]*"/>', f'<dimension ref="A1:K{leg}"/>', s)
    s = re.sub(r'<selection [^>]*/>', '<selection activeCell="A1" sqref="A1"/>', s)
    s = re.sub(r'<cols>.*?</cols>', f'<cols>{cols}</cols>', s, flags=re.S)
    s = re.sub(r'<sheetData>.*?</sheetData>', '<sheetData>' + "".join(rows) + '</sheetData>', s, flags=re.S)
    s = re.sub(r'<mergeCells .*?</mergeCells>', f'<mergeCells count="{len(merges)}">'
               + "".join(f'<mergeCell ref="{m}"/>' for m in merges) + '</mergeCells>', s, flags=re.S)
    return s

def main(modelo, destino):
    zin = zipfile.ZipFile(modelo)
    wb = zin.read("xl/workbook.xml").decode("utf-8")
    rels = zin.read("xl/_rels/workbook.xml.rels").decode("utf-8")
    rid = re.search(r'<sheet name="CAIXA BRANCA \(ESTÁTICO\)"[^>]*r:id="(rId\d+)"', wb).group(1)
    alvo = "xl/" + re.search(rf'Id="{rid}"[^>]*Target="([^"]+)"', rels).group(1)
    with zipfile.ZipFile(destino, "w", zipfile.ZIP_DEFLATED) as zout:
        for info in zin.infolist():
            dados = zin.read(info.filename)
            if info.filename == alvo:
                dados = montar_sheet(dados.decode("utf-8")).encode("utf-8")
            zout.writestr(info, dados)
    print(f"{destino}: aba '{alvo}' preenchida com {len(ITENS)} itens")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
