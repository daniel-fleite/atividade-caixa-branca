"""Gera os grafos de fluxo de controle (SVG) do código ORIGINAL. Uso: python3 gerar_diagramas.py"""
import math

R = 22

def svg(titulo, nos, arestas, regioes, legenda, resumo, altura, arquivo):
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" width="980" height="{altura}" viewBox="0 0 980 {altura}" font-family="Helvetica, Arial, sans-serif">',
           '<rect width="100%" height="100%" fill="#ffffff"/>',
           '<defs><marker id="a" viewBox="0 0 10 10" refX="10" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#333"/></marker>'
           '<marker id="ae" viewBox="0 0 10 10" refX="10" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#c62828"/></marker></defs>',
           f'<text x="20" y="32" font-size="20" font-weight="bold" fill="#111">{titulo}</text>']
    for (a, b, rot, exc, *curva) in arestas:
        (x1, y1), (x2, y2) = nos[a], nos[b]
        cor, mk, dash = ("#c62828", "ae", ' stroke-dasharray="6,4"') if exc else ("#333", "a", "")
        if curva:
            cx, cy = curva[0]
            d1 = math.hypot(cx - x1, cy - y1); d2 = math.hypot(x2 - cx, y2 - cy)
            sx, sy = x1 + (cx - x1) * R / d1, y1 + (cy - y1) * R / d1
            ex, ey = x2 - (x2 - cx) * (R + 2) / d2, y2 - (y2 - cy) * (R + 2) / d2
            out.append(f'<path d="M{sx:.1f},{sy:.1f} Q{cx},{cy} {ex:.1f},{ey:.1f}" fill="none" stroke="{cor}" stroke-width="2"{dash} marker-end="url(#{mk})"/>')
            lx, ly = (x1 + 2 * cx + x2) / 4, (y1 + 2 * cy + y2) / 4
        else:
            d = math.hypot(x2 - x1, y2 - y1); ux, uy = (x2 - x1) / d, (y2 - y1) / d
            out.append(f'<line x1="{x1+ux*R:.1f}" y1="{y1+uy*R:.1f}" x2="{x2-ux*(R+2):.1f}" y2="{y2-uy*(R+2):.1f}" stroke="{cor}" stroke-width="2"{dash} marker-end="url(#{mk})"/>')
            lx, ly = (x1 + x2) / 2, (y1 + y2) / 2
        if rot:
            out.append(f'<text x="{lx+8:.0f}" y="{ly+4:.0f}" font-size="13" fill="{cor}">{rot}</text>')
    for (x, y, txt) in regioes:
        out.append(f'<text x="{x}" y="{y}" font-size="15" font-style="italic" fill="#1565c0">{txt}</text>')
    for n, (x, y) in nos.items():
        fill = "#fff3e0" if n in legenda.get("_exc", []) else "#e3f2fd"
        out.append(f'<circle cx="{x}" cy="{y}" r="{R}" fill="{fill}" stroke="#0d47a1" stroke-width="2"/>')
        out.append(f'<text x="{x}" y="{y+6}" font-size="17" font-weight="bold" text-anchor="middle" fill="#0d47a1">{n}</text>')
    y = 70
    out.append(f'<text x="560" y="{y}" font-size="15" font-weight="bold" fill="#111">Nós (linhas do original)</text>')
    for n, txt in legenda["itens"]:
        y += 24
        out.append(f'<text x="560" y="{y}" font-size="13" fill="#222"><tspan font-weight="bold">{n}</tspan>: {txt}</text>')
    y += 40
    out.append(f'<text x="560" y="{y}" font-size="15" font-weight="bold" fill="#111">Cálculo</text>')
    for linha in resumo:
        y += 22
        out.append(f'<text x="560" y="{y}" font-size="13" fill="#222">{linha}</text>')
    y += 34
    out.append(f'<line x1="560" y1="{y}" x2="600" y2="{y}" stroke="#333" stroke-width="2" marker-end="url(#a)"/><text x="610" y="{y+4}" font-size="12">aresta normal</text>')
    y += 22
    out.append(f'<line x1="560" y1="{y}" x2="600" y2="{y}" stroke="#c62828" stroke-width="2" stroke-dasharray="6,4" marker-end="url(#ae)"/><text x="610" y="{y+4}" font-size="12">aresta excepcional (desvio para catch)</text>')
    out.append('</svg>')
    open(arquivo, "w", encoding="utf-8").write("\n".join(out))

# ---------------- abrirConexao()
svg("Grafo de fluxo — abrirConexao()  (AutenticacaoLegada, L11-20)",
    {1: (260, 80), 2: (260, 190), 3: (400, 300), 4: (260, 410), 5: (260, 510)},
    [(1, 2, "e1", False), (2, 4, "e2: sucesso", False), (2, 3, "e3: Exception", True),
     (3, 4, "e4", False), (4, 5, "e5", False)],
    [(312, 350, "R1"), (90, 300, "R2 (externa)")],
    {"itens": [(1, "entrada; conexao = null (L12)"),
               (2, "try: url; DriverManager.getConnection (L14-15)"),
               (3, "catch (Exception e) — vazio (L16-18)"),
               (4, "return conexao (L19)"),
               (5, "saída do método (L20)")], "_exc": [3]},
    ["N = 5   E = 5   P = 1",
     "V(G) = E − N + 2P = 5 − 5 + 2 = 2",
     "Decisões: 1 (desvio try→catch) + 1 = 2",
     "Regiões: R1 + R2 = 2"],
    570, "grafo_abrirConexao.svg")

# ---------------- autenticar()
svg("Grafo de fluxo — autenticar(usuario, senha)  (AutenticacaoLegada, L22-37)",
    {1: (260, 80), 2: (260, 180), 3: (260, 280), 4: (150, 380), 5: (420, 380), 6: (260, 480), 7: (260, 570)},
    [(1, 2, "e1", False), (2, 3, "e2", False), (2, 5, "e3: Exception", True),
     (3, 4, "e4: true", False), (3, 6, "e5: false", False), (4, 6, "e6", False),
     (5, 6, "e7", False), (6, 7, "e8", False)],
    [(205, 385, "R1"), (320, 345, "R2"), (60, 330, "R3 (externa)")],
    {"itens": [(1, "entrada; conexao = abrirConexao(); monta sql (L23-25)"),
               (2, "try: createStatement(); executeQuery(sql) (L27-28)"),
               (3, "if (resultado.next()) (L29)"),
               (4, "ultimoUsuario = getString; autenticado = true (L30-31)"),
               (5, "catch (Exception e) — vazio (L33-35)"),
               (6, "return autenticado (L36)"),
               (7, "saída do método (L37)")], "_exc": [5]},
    ["N = 7   E = 8   P = 1",
     "V(G) = E − N + 2P = 8 − 7 + 2 = 3",
     "Decisões: if (1) + desvio try→catch (1) + 1 = 3",
     "Regiões: R1 + R2 + R3 = 3"],
    630, "grafo_autenticar.svg")
print("SVGs gerados")
