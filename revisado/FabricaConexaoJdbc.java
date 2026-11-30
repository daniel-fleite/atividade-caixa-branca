import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Fábrica de conexões JDBC configurada por variáveis de ambiente.
 * Correção: credenciais NÃO ficam mais no código-fonte (antes: usuário root e senha fixos na URL).
 *
 * Variáveis: AUTH_DB_URL, AUTH_DB_USER, AUTH_DB_PASSWORD.
 */
public final class FabricaConexaoJdbc implements FabricaConexao {
    private final String url;
    private final String usuario;
    private final String senha;

    public FabricaConexaoJdbc(String url, String usuario, String senha) {
        this.url = Objects.requireNonNull(url, "url do banco não configurada");
        this.usuario = Objects.requireNonNull(usuario, "usuário do banco não configurado");
        this.senha = Objects.requireNonNull(senha, "senha do banco não configurada");
    }

    /** Lê a configuração do ambiente; falha cedo e com mensagem clara se faltar algo. */
    public static FabricaConexaoJdbc doAmbiente() {
        return new FabricaConexaoJdbc(
                System.getenv("AUTH_DB_URL"),
                System.getenv("AUTH_DB_USER"),
                System.getenv("AUTH_DB_PASSWORD"));
    }

    @Override
    public Connection abrir() throws SQLException {
        DriverManager.setLoginTimeout(5); // evita bloqueio indefinido
        return DriverManager.getConnection(url, usuario, senha);
    }
}
