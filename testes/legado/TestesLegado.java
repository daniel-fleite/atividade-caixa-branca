import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;

/**
 * Testes do código ORIGINAL (sem nenhuma alteração nele).
 * O banco MySQL é substituído por BancoFalso, registrado no DriverManager
 * para URLs "jdbc:mysql:" — assim os caminhos C1/C2/C3 são induzidos sem servidor externo.
 *
 * CT-L01..CT-L07: cobrem os caminhos básicos (esperado = comportamento do caminho).
 * DF-L01..DF-L09: demonstram DEFEITOS (esperado = comportamento correto/seguro).
 *                 Estes FALHAM de propósito no legado — a falha é a evidência.
 */
public class TestesLegado {

    interface Acao { String executar(BancoFalso banco) throws Exception; }

    static BancoFalso bancoPadrao() {
        return new BancoFalso()
                .comUsuario("ana", "segredo1", "Ana Souza")
                .comUsuario("admin", "Adm#2024", "Administrador");
    }

    /** Executa com o driver falso registrado (banco "no ar"). */
    static String comBanco(BancoFalso banco, Acao acao) throws Exception {
        Driver d = banco.driver();
        DriverManager.registerDriver(d);
        try {
            return acao.executar(banco);
        } finally {
            DriverManager.deregisterDriver(d);
        }
    }

    public static void main(String[] args) {
        Executor ex = new Executor("Suíte LEGADO (original/AutenticacaoLegada.java)");

        // ---------------- abrirConexao()
        ex.caso("CT-L01", "abrirConexao", "A-C1 (1-2-4-5)", "-", "driver jdbc:mysql disponível",
                "conexão != null", () -> comBanco(bancoPadrao(), b -> {
                    Connection c = new AutenticacaoLegada().abrirConexao();
                    return c != null ? "conexão != null" : "null";
                }));
        ex.caso("CT-L02", "abrirConexao", "A-C2 (1-2-3-4-5)", "-", "nenhum driver/banco indisponível",
                "null", () -> {
                    Connection c = new AutenticacaoLegada().abrirConexao();
                    return c == null ? "null" : "conexão != null";
                });

        // ---------------- autenticar()
        ex.caso("CT-L03", "autenticar", "B-C1 (1-2-3-4-6-7)", "ana / segredo1", "usuário existe; objeto novo",
                "true; ultimo=Ana Souza", () -> comBanco(bancoPadrao(), b -> {
                    AutenticacaoLegada a = new AutenticacaoLegada();
                    return a.autenticar("ana", "segredo1") + "; ultimo=" + a.getUltimoUsuario();
                }));
        ex.caso("CT-L04", "autenticar", "B-C2 (1-2-3-6-7)", "ana / errada", "objeto novo (autenticado=false)",
                "false", () -> comBanco(bancoPadrao(), b -> String.valueOf(new AutenticacaoLegada().autenticar("ana", "errada"))));
        ex.caso("CT-L05", "autenticar", "B-C2 (1-2-3-6-7)", "\"\" / \"\" (limite: vazios)", "objeto novo",
                "false", () -> comBanco(bancoPadrao(), b -> String.valueOf(new AutenticacaoLegada().autenticar("", ""))));
        ex.caso("CT-L06", "autenticar + abrirConexao", "A-C2 -> B-C3 (1-2-5-6-7)", "ana / segredo1",
                "banco indisponível (abrirConexao retorna null -> NPE engolida)",
                "false", () -> String.valueOf(new AutenticacaoLegada().autenticar("ana", "segredo1")));
        ex.caso("CT-L07", "autenticar", "B-C1 (1-2-3-4-6-7)", "admin / Adm#2024", "usuário existe",
                "true; ultimo=Administrador", () -> comBanco(bancoPadrao(), b -> {
                    AutenticacaoLegada a = new AutenticacaoLegada();
                    return a.autenticar("admin", "Adm#2024") + "; ultimo=" + a.getUltimoUsuario();
                }));

        // ---------------- Demonstração de defeitos (devem FALHAR no legado)
        ex.caso("DF-L01", "autenticar", "B-C1", "ana / ' OR '1'='1", "senha correta NÃO informada",
                "false", () -> comBanco(bancoPadrao(), b ->
                        String.valueOf(new AutenticacaoLegada().autenticar("ana", "' OR '1'='1"))));
        ex.caso("DF-L02", "autenticar", "B-C1", "admin' --  / qualquer", "senha não informada",
                "false", () -> comBanco(bancoPadrao(), b ->
                        String.valueOf(new AutenticacaoLegada().autenticar("admin' -- ", "qualquer"))));
        ex.caso("DF-L03", "autenticar", "B-C1 depois B-C2", "1º ana/segredo1; 2º ana/errada", "mesma instância",
                "2ª chamada=false", () -> comBanco(bancoPadrao(), b -> {
                    AutenticacaoLegada a = new AutenticacaoLegada();
                    a.autenticar("ana", "segredo1");
                    return "2ª chamada=" + a.autenticar("ana", "errada");
                }));
        ex.caso("DF-L04", "autenticar", "B-C1 depois B-C2", "1º ana/segredo1; 2º admin/errada", "mesma instância",
                "ultimo=\"\"", () -> comBanco(bancoPadrao(), b -> {
                    AutenticacaoLegada a = new AutenticacaoLegada();
                    a.autenticar("ana", "segredo1");
                    a.autenticar("admin", "errada");
                    return "ultimo=\"" + a.getUltimoUsuario() + "\"";
                }));
        ex.caso("DF-L05", "autenticar + abrirConexao", "B-C1, B-C2", "3 tentativas", "banco disponível",
                "recursos não fechados=0", () -> comBanco(bancoPadrao(), b -> {
                    AutenticacaoLegada a = new AutenticacaoLegada();
                    a.autenticar("ana", "segredo1");
                    a.autenticar("ana", "x");
                    a.autenticar("zé", "y");
                    return "recursos não fechados=" + b.recursosNaoFechados();
                }));
        ex.caso("DF-L06", "abrirConexao", "A-C1", "-", "inspeção da URL usada",
                "URL sem credenciais", () -> comBanco(bancoPadrao(), b -> {
                    new AutenticacaoLegada().abrirConexao();
                    return b.ultimaUrl.contains("password=") ? "URL contém user=root&password=***" : "URL sem credenciais";
                }));
        ex.caso("DF-L07", "autenticar + abrirConexao", "A-C2 -> B-C3", "ana / segredo1", "banco indisponível",
                "exceção: falha de infraestrutura sinalizada", () -> {
                    boolean r = new AutenticacaoLegada().autenticar("ana", "segredo1");
                    return "retornou " + r + " silenciosamente";
                });
        ex.caso("DF-L08", "autenticar", "B-C2", "null / null", "objeto novo",
                "exceção: IllegalArgumentException", () -> comBanco(bancoPadrao(), b -> {
                    boolean r = new AutenticacaoLegada().autenticar(null, null);
                    return "retornou " + r + "; SQL=" + b.sqlExecutados.get(0);
                }));
        ex.caso("DF-L09", "autenticar", "B-C3 (1-2-5-6-7)", "O'Brien / pw1", "usuário O'Brien existe com senha pw1",
                "true", () -> comBanco(bancoPadrao().comUsuario("O'Brien", "pw1", "Pat O'Brien"), b ->
                        String.valueOf(new AutenticacaoLegada().autenticar("O'Brien", "pw1"))));

        int falhas = ex.relatorio();
        System.out.println("Observação: no legado, falhas em DF-* são ESPERADAS (comprovam defeitos). Falhas em CT-*: " 
                + "verificar a tabela acima.");
        System.exit(0); // a suíte do legado documenta defeitos; não quebra o script
    }
}
