import java.sql.Connection;
import java.sql.SQLException;

/**
 * Abstração de "quem abre conexões". Permite trocar o banco real por um
 * dublê de teste (injeção de dependência) sem alterar a regra de autenticação.
 */
@FunctionalInterface
public interface FabricaConexao {
    Connection abrir() throws SQLException;
}
