/**
 * Falha de infraestrutura (banco indisponível, SQL inválido, etc.).
 * Distingue "erro do sistema" de "credenciais inválidas" — no legado as duas
 * situações viravam o mesmo "false" silencioso.
 */
public class FalhaAcessoDadosException extends RuntimeException {
    public FalhaAcessoDadosException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
