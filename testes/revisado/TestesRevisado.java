import java.sql.Connection;
import java.sql.SQLException;

/**
 * Testes da versão REVISADA. Usa BancoFalso como FabricaConexao (dublê injetado).
 * Todos devem PASSAR; os IDs DF-R* repetem os cenários de defeito do legado e comprovam a correção.
 */
public class TestesRevisado {
    static final int ITER = 1_000; // iterações baixas só para os testes ficarem rápidos

    static BancoFalso banco() {
        return new BancoFalso()
                .comUsuario("ana", HashSenha.gerar("segredo1", ITER), "Ana Souza")
                .comUsuario("admin", HashSenha.gerar("Adm#2024", ITER), "Administrador")
                .comUsuario("O'Brien", HashSenha.gerar("pw1", ITER), "Pat O'Brien");
    }

    static AutenticacaoRevisada auth(BancoFalso b) {
        return new AutenticacaoRevisada(b::novaConexao);
    }

    static AutenticacaoRevisada authBancoFora() {
        return new AutenticacaoRevisada(() -> { throw new SQLException("Connection refused"); });
    }

    static String exc(Runnable r) {
        try {
            r.run();
            return "sem exceção";
        } catch (RuntimeException e) {
            return "exceção: " + e.getClass().getSimpleName();
        }
    }

    public static void main(String[] args) {
        Executor ex = new Executor("Suíte REVISADO (revisado/AutenticacaoRevisada.java)");

        // ---------------- abrirConexao()
        ex.caso("CT-R01", "abrirConexao", "A'-C1", "-", "fábrica disponível", "conexão != null", () -> {
            Connection c = auth(banco()).abrirConexao();
            c.close();
            return c != null ? "conexão != null" : "null";
        });
        ex.caso("CT-R02", "abrirConexao", "A'-C2", "-", "fábrica lança SQLException",
                "exceção: FalhaAcessoDadosException", () -> exc(() -> authBancoFora().abrirConexao()));

        // ---------------- autenticar()
        ex.caso("CT-R03", "autenticar", "B'-C1", "ana / segredo1", "usuário existe", "true; ultimo=Ana Souza", () -> {
            AutenticacaoRevisada a = auth(banco());
            return a.autenticar("ana", "segredo1") + "; ultimo=" + a.getUltimoUsuario();
        });
        ex.caso("CT-R04", "autenticar", "B'-C2 (hash não confere)", "ana / errada", "usuário existe", "false",
                () -> String.valueOf(auth(banco()).autenticar("ana", "errada")));
        ex.caso("CT-R05", "autenticar", "B'-C3 (sem linha)", "joao / x", "usuário não existe", "false",
                () -> String.valueOf(auth(banco()).autenticar("joao", "x")));
        ex.caso("CT-R06", "autenticar", "B'-C4 (SQLException)", "ana / segredo1", "consulta falha no banco",
                "exceção: FalhaAcessoDadosException", () -> {
                    BancoFalso b = banco();
                    b.falharAoConsultar = true;
                    return exc(() -> auth(b).autenticar("ana", "segredo1"));
                });
        ex.caso("CT-R07", "autenticar + abrirConexao", "A'-C2 -> B'", "ana / segredo1", "banco indisponível",
                "exceção: FalhaAcessoDadosException", () -> exc(() -> authBancoFora().autenticar("ana", "segredo1")));
        ex.caso("CT-R08", "autenticar (validação)", "V-C2", "null / x", "-", "exceção: IllegalArgumentException",
                () -> exc(() -> auth(banco()).autenticar(null, "x")));
        ex.caso("CT-R09", "autenticar (validação)", "V-C3", "ana / \"   \"", "-", "exceção: IllegalArgumentException",
                () -> exc(() -> auth(banco()).autenticar("ana", "   ")));
        ex.caso("CT-R10", "autenticar (limite)", "V-C4", "usuario com 129 chars", "-", "exceção: IllegalArgumentException",
                () -> exc(() -> auth(banco()).autenticar("a".repeat(129), "x")));
        ex.caso("CT-R11", "autenticar (limite)", "V-C1 + B'-C3", "usuario com 128 chars", "-", "false",
                () -> String.valueOf(auth(banco()).autenticar("a".repeat(128), "x")));
        ex.caso("CT-R12", "autenticar", "B'-C2", "ana / hash corrompido no banco", "senha_hash inválido",
                "false", () -> {
                    BancoFalso b = new BancoFalso().comUsuario("ana", "texto-puro-legado", "Ana");
                    return String.valueOf(auth(b).autenticar("ana", "texto-puro-legado"));
                });

        // ---------------- Defeitos do legado, agora corrigidos
        ex.caso("DF-R01", "autenticar", "B'-C2", "ana / ' OR '1'='1", "-", "false",
                () -> String.valueOf(auth(banco()).autenticar("ana", "' OR '1'='1")));
        ex.caso("DF-R02", "autenticar", "B'-C3", "admin' --  / qualquer", "-", "false",
                () -> String.valueOf(auth(banco()).autenticar("admin' -- ", "qualquer")));
        ex.caso("DF-R03", "autenticar", "B'-C1 depois B'-C2", "1º ana/segredo1; 2º ana/errada", "mesma instância",
                "2ª chamada=false", () -> {
                    AutenticacaoRevisada a = auth(banco());
                    a.autenticar("ana", "segredo1");
                    return "2ª chamada=" + a.autenticar("ana", "errada");
                });
        ex.caso("DF-R04", "autenticar", "B'-C1 depois B'-C2", "1º ana/segredo1; 2º admin/errada", "mesma instância",
                "ultimo=\"\"", () -> {
                    AutenticacaoRevisada a = auth(banco());
                    a.autenticar("ana", "segredo1");
                    a.autenticar("admin", "errada");
                    return "ultimo=\"" + a.getUltimoUsuario() + "\"";
                });
        ex.caso("DF-R05", "autenticar", "B'-C1, C2, C3, C4", "4 tentativas (inclui falha SQL)", "-",
                "recursos não fechados=0", () -> {
                    BancoFalso b = banco();
                    AutenticacaoRevisada a = auth(b);
                    a.autenticar("ana", "segredo1");
                    a.autenticar("ana", "x");
                    a.autenticar("zé", "y");
                    b.falharAoConsultar = true;
                    exc(() -> a.autenticar("ana", "segredo1"));
                    return "recursos não fechados=" + b.recursosNaoFechados();
                });
        ex.caso("CT-R15", "autenticar", "B'-C3", "admin' --  / x", "inspeção do SQL enviado",
                "SQL usa parâmetro ?", () -> {
                    BancoFalso b = banco();
                    auth(b).autenticar("admin' -- ", "x");
                    return b.sqlExecutados.get(0).endsWith("usuario = ?") ? "SQL usa parâmetro ?" : b.sqlExecutados.get(0);
                });
        ex.caso("DF-R06", "FabricaConexaoJdbc", "-", "-", "varredura de revisado/*.java",
                "nenhuma credencial no código", () -> {
                    for (java.nio.file.Path f : java.nio.file.Files.newDirectoryStream(java.nio.file.Path.of("revisado"), "*.java")) {
                        String src = java.nio.file.Files.readString(f);
                        if (src.contains("password=123") || src.contains("user=root")) return "credencial em " + f;
                    }
                    return "nenhuma credencial no código";
                });
        ex.caso("DF-R08", "autenticar", "V-C2", "null / null", "-", "exceção: IllegalArgumentException",
                () -> exc(() -> auth(banco()).autenticar(null, null)));
        ex.caso("DF-R07", "autenticar + abrirConexao", "A'-C2 -> B'", "ana / segredo1", "banco indisponível",
                "causa preservada: Connection refused", () -> {
                    try {
                        authBancoFora().autenticar("ana", "segredo1");
                        return "sem exceção";
                    } catch (FalhaAcessoDadosException e) {
                        return "causa preservada: " + e.getCause().getMessage();
                    }
                });
        ex.caso("DF-R09", "autenticar", "B'-C1", "O'Brien / pw1", "usuário com apóstrofo existe", "true",
                () -> String.valueOf(auth(banco()).autenticar("O'Brien", "pw1")));
        ex.caso("CT-R13", "HashSenha", "-", "mesma senha 2x", "-", "hashes diferentes (salt)", () ->
                HashSenha.gerar("abc", ITER).equals(HashSenha.gerar("abc", ITER)) ? "hashes iguais" : "hashes diferentes (salt)");
        ex.caso("CT-R14", "FabricaConexaoJdbc", "-", "url null", "variável de ambiente ausente",
                "exceção: NullPointerException", () -> exc(() -> new FabricaConexaoJdbc(null, "u", "s")));

        int falhas = ex.relatorio();
        System.exit(falhas == 0 ? 0 : 1);
    }
}
