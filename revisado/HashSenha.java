import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hash de senha com PBKDF2-HMAC-SHA256 e salt aleatório.
 * Formato armazenado: pbkdf2$<iteracoes>$<salt base64>$<hash base64>
 * Correção: o legado comparava a senha em texto puro dentro do SQL.
 */
public final class HashSenha {
    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
    private static final int TAMANHO_SALT = 16;
    private static final int TAMANHO_HASH_BITS = 256;
    public static final int ITERACOES_PADRAO = 210_000;

    private HashSenha() {
    }

    public static String gerar(String senha) {
        return gerar(senha, ITERACOES_PADRAO);
    }

    public static String gerar(String senha, int iteracoes) {
        byte[] salt = new byte[TAMANHO_SALT];
        new SecureRandom().nextBytes(salt);
        byte[] hash = derivar(senha.toCharArray(), salt, iteracoes);
        Base64.Encoder b64 = Base64.getEncoder();
        return "pbkdf2$" + iteracoes + "$" + b64.encodeToString(salt) + "$" + b64.encodeToString(hash);
    }

    /** Retorna true somente se a senha corresponder ao hash armazenado. Hash malformado => false. */
    public static boolean verificar(String senha, String armazenado) {
        if (armazenado == null) {
            return false;
        }
        String[] partes = armazenado.split("\\$");
        if (partes.length != 4 || !"pbkdf2".equals(partes[0])) {
            return false;
        }
        try {
            int iteracoes = Integer.parseInt(partes[1]);
            byte[] salt = Base64.getDecoder().decode(partes[2]);
            byte[] esperado = Base64.getDecoder().decode(partes[3]);
            byte[] obtido = derivar(senha.toCharArray(), salt, iteracoes);
            return MessageDigest.isEqual(esperado, obtido); // comparação em tempo constante
        } catch (IllegalArgumentException e) { // número ou base64 inválidos
            return false;
        }
    }

    private static byte[] derivar(char[] senha, byte[] salt, int iteracoes) {
        PBEKeySpec spec = new PBEKeySpec(senha, salt, iteracoes, TAMANHO_HASH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 indisponível na JVM", e);
        } finally {
            spec.clearPassword();
        }
    }
}
