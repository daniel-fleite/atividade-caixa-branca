import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Versão revisada de AutenticacaoLegada.
 *
 * Principais correções (ver README, seção 8):
 *  - SQL parametrizado (PreparedStatement) — elimina SQL injection;
 *  - senha verificada por hash PBKDF2 com salt, nunca comparada em texto puro;
 *  - credenciais do banco fora do código (FabricaConexaoJdbc.doAmbiente());
 *  - try-with-resources fecha Connection, PreparedStatement e ResultSet;
 *  - nenhuma exceção é engolida: falhas de infraestrutura viram FalhaAcessoDadosException;
 *  - estado (autenticado/ultimoUsuario) é reiniciado a cada tentativa;
 *  - validação de entrada (null/vazio).
 */
public class AutenticacaoRevisada {
    static final String SQL_BUSCA_USUARIO =
            "SELECT nome, senha_hash FROM usuarios WHERE usuario = ?";
    private static final int TAMANHO_MAXIMO = 128;

    private final FabricaConexao fabrica;
    private String ultimoUsuario = "";
    private boolean autenticado = false;

    public AutenticacaoRevisada(FabricaConexao fabrica) {
        this.fabrica = Objects.requireNonNull(fabrica, "fabrica de conexões é obrigatória");
    }

    /**
     * Abre uma conexão com o banco.
     * @return conexão aberta (nunca null)
     * @throws FalhaAcessoDadosException se não for possível conectar
     */
    public Connection abrirConexao() {
        try {
            return fabrica.abrir();
        } catch (SQLException e) {
            throw new FalhaAcessoDadosException("Não foi possível abrir conexão com o banco", e);
        }
    }

    /**
     * Autentica um usuário.
     * @return true se usuário existe e a senha confere; false caso contrário
     * @throws IllegalArgumentException se usuario/senha forem nulos, vazios ou longos demais
     * @throws FalhaAcessoDadosException em falha de banco (não é mais silenciada)
     */
    public boolean autenticar(String usuario, String senha) {
        // Estado da tentativa anterior nunca "vaza" para a próxima (bug crítico do legado).
        autenticado = false;
        ultimoUsuario = "";
        exigirPreenchido(usuario, "usuario");
        exigirPreenchido(senha, "senha");

        try (Connection conexao = abrirConexao();
             PreparedStatement comando = conexao.prepareStatement(SQL_BUSCA_USUARIO)) {
            comando.setString(1, usuario);
            try (ResultSet resultado = comando.executeQuery()) {
                if (resultado.next() && HashSenha.verificar(senha, resultado.getString("senha_hash"))) {
                    ultimoUsuario = resultado.getString("nome");
                    autenticado = true;
                }
            }
        } catch (SQLException e) {
            throw new FalhaAcessoDadosException("Falha ao consultar usuário", e);
        }
        return autenticado;
    }

    /** Nome do último usuário autenticado com sucesso; vazio se a última tentativa falhou. */
    public String getUltimoUsuario() {
        return ultimoUsuario;
    }

    public boolean isAutenticado() {
        return autenticado;
    }

    private static void exigirPreenchido(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " é obrigatório");
        }
        if (valor.length() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException(campo + " excede " + TAMANHO_MAXIMO + " caracteres");
        }
    }
}
