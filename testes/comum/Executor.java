import java.util.ArrayList;
import java.util.List;

/** Mini-framework de testes repetível (sem dependências): registra e imprime a matriz de resultados. */
public class Executor {
    public interface Corpo { String executar() throws Exception; }

    private record Caso(String id, String metodo, String caminho, String entrada, String preCondicao,
                        String esperado, String observado, boolean passou) { }

    private final List<Caso> casos = new ArrayList<>();
    private final String suite;

    public Executor(String suite) { this.suite = suite; }

    /**
     * O corpo devolve o resultado observado como texto; o teste passa se for igual ao esperado.
     * Exceções inesperadas viram "exceção: Tipo: msg" (também comparadas ao esperado).
     */
    public void caso(String id, String metodo, String caminho, String entrada, String preCondicao,
                     String esperado, Corpo corpo) {
        String observado;
        try {
            observado = corpo.executar();
        } catch (Throwable e) {
            observado = "exceção: " + e.getClass().getSimpleName();
        }
        casos.add(new Caso(id, metodo, caminho, entrada, preCondicao, esperado, observado,
                esperado.equals(observado)));
    }

    /** Imprime a matriz em Markdown e retorna o número de falhas. */
    public int relatorio() {
        System.out.println("## " + suite);
        System.out.println();
        System.out.println("| ID | Método | Caminho | Entrada | Pré-condição | Esperado | Observado | Situação |");
        System.out.println("|---|---|---|---|---|---|---|---|");
        int falhas = 0;
        for (Caso c : casos) {
            if (!c.passou) falhas++;
            System.out.println("| " + String.join(" | ", c.id, c.metodo, c.caminho, esc(c.entrada),
                    esc(c.preCondicao), esc(c.esperado), esc(c.observado), c.passou ? "PASSOU" : "**FALHOU**") + " |");
        }
        System.out.println();
        System.out.println("Total: " + casos.size() + " | Passou: " + (casos.size() - falhas) + " | Falhou: " + falhas);
        System.out.println();
        return falhas;
    }

    private static String esc(String s) { return s.replace("|", "\\|"); }
}
