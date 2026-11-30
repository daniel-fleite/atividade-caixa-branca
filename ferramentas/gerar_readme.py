"""Monta README.md a partir do template + achados.py + saídas reais dos testes (evidencias/)."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from achados import ACHADOS

def tabela_testes(arquivo, fonte):
    linhas = []
    for l in open(arquivo, encoding="utf-8").read().splitlines():
        if l.startswith("## ") or l.startswith("Observação"):
            continue
        if l.startswith("| ID |"):
            l += " Evidência |"
        elif l.startswith("|---"):
            l += "---|"
        elif l.startswith("| "):
            l += f" [{fonte}](testes/{fonte}) + [saída]({arquivo}) |"
        elif l.startswith("Total"):
            l = f"**{l}**"
        linhas.append(l)
    return "\n".join(linhas).strip()

def tabela_achados():
    out = ["| ID | Local | Ocorrência | Categoria | Severidade | Recomendação |", "|---|---|---|---|---|---|"]
    for a in ACHADOS:
        out.append("| " + " | ".join([a[0], a[1], a[3], a[4], f"**{a[5]}**", a[8]]).replace("\n", " ") + " |")
    return "\n".join(out)

URL = os.environ.get("REPO_URL", "https://github.com/<usuario>/atividade-caixa-branca")
t = open("ferramentas/README.template.md", encoding="utf-8").read()
t = t.replace("{{URL}}", URL)
t = t.replace("{{ACHADOS}}", tabela_achados())
t = t.replace("{{LEGADO}}", tabela_testes("evidencias/saida_testes_legado.md", "legado/TestesLegado.java"))
t = t.replace("{{REVISADO}}", tabela_testes("evidencias/saida_testes_revisado.md", "revisado/TestesRevisado.java"))
open("README.md", "w", encoding="utf-8").write(t)
print("README.md gerado")
