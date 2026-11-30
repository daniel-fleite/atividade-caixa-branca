import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Dublê de teste (fake) de um banco JDBC, sem dependências externas.
 * - Interpreta um subconjunto de SQL: SELECT cols FROM usuarios WHERE expr
 *   (expr com =, AND, OR, literais '...', parâmetros ? e comentário --).
 *   Isso permite demonstrar SQL injection de forma realista no código legado.
 * - Conta recursos abertos/fechados (Connection, Statement, ResultSet).
 * - Pode ser registrado no DriverManager (para o legado) ou usado como FabricaConexao.
 */
public class BancoFalso {
    public final List<Map<String, String>> linhas = new ArrayList<>();
    public final List<String> sqlExecutados = new ArrayList<>();
    public String ultimaUrl;
    public boolean falharAoConsultar = false;
    public int conexoesAbertas, conexoesFechadas;
    public int comandosAbertos, comandosFechados;
    public int resultadosAbertos, resultadosFechados;

    public BancoFalso comUsuario(String usuario, String senhaOuHash, String nome) {
        Map<String, String> l = new LinkedHashMap<>();
        l.put("usuario", usuario);
        l.put("senha", senhaOuHash);      // coluna usada pelo legado (texto puro)
        l.put("senha_hash", senhaOuHash); // coluna usada pela versão revisada
        l.put("nome", nome);
        linhas.add(l);
        return this;
    }

    public int recursosNaoFechados() {
        return (conexoesAbertas - conexoesFechadas) + (comandosAbertos - comandosFechados)
                + (resultadosAbertos - resultadosFechados);
    }

    // ------------------------------------------------------------------ JDBC
    public Connection novaConexao() {
        conexoesAbertas++;
        boolean[] fechada = {false};
        InvocationHandler h = (proxy, m, args) -> {
            switch (m.getName()) {
                case "createStatement": return novoComando(null);
                case "prepareStatement": return novoComando((String) args[0]);
                case "close": if (!fechada[0]) { fechada[0] = true; conexoesFechadas++; } return null;
                case "isClosed": return fechada[0];
                case "toString": return "ConexaoFalsa";
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == args[0];
                default: return padrao(m.getReturnType());
            }
        };
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {Connection.class}, h);
    }

    private Object novoComando(String sqlPreparado) {
        comandosAbertos++;
        boolean[] fechado = {false};
        Map<Integer, String> params = new HashMap<>();
        InvocationHandler h = (proxy, m, args) -> {
            switch (m.getName()) {
                case "setString": params.put((Integer) args[0], (String) args[1]); return null;
                case "executeQuery": {
                    String sql = sqlPreparado != null ? sqlPreparado : (String) args[0];
                    return novoResultado(executar(sql, params));
                }
                case "close": if (!fechado[0]) { fechado[0] = true; comandosFechados++; } return null;
                case "toString": return "ComandoFalso";
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == args[0];
                default: return padrao(m.getReturnType());
            }
        };
        Class<?> tipo = sqlPreparado != null ? PreparedStatement.class : Statement.class;
        return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {tipo}, h);
    }

    private ResultSet novoResultado(List<Map<String, String>> dados) {
        resultadosAbertos++;
        int[] cursor = {-1};
        boolean[] fechado = {false};
        InvocationHandler h = (proxy, m, args) -> {
            switch (m.getName()) {
                case "next": cursor[0]++; return cursor[0] < dados.size();
                case "getString": {
                    String col = (String) args[0];
                    Map<String, String> linha = dados.get(cursor[0]);
                    if (!linha.containsKey(col)) throw new SQLException("Column '" + col + "' not found");
                    return linha.get(col);
                }
                case "close": if (!fechado[0]) { fechado[0] = true; resultadosFechados++; } return null;
                case "toString": return "ResultadoFalso";
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == args[0];
                default: return padrao(m.getReturnType());
            }
        };
        return (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ResultSet.class}, h);
    }

    private static Object padrao(Class<?> t) {
        if (t == boolean.class) return false;
        if (t == int.class) return 0;
        if (t == long.class) return 0L;
        return null;
    }

    /** Driver que atende URLs jdbc:mysql: — usado para testar o legado sem MySQL real. */
    public Driver driver() {
        BancoFalso banco = this;
        return new Driver() {
            public Connection connect(String url, Properties info) {
                if (!acceptsURL(url)) return null;
                banco.ultimaUrl = url;
                return banco.novaConexao();
            }
            public boolean acceptsURL(String url) { return url != null && url.startsWith("jdbc:mysql:"); }
            public DriverPropertyInfo[] getPropertyInfo(String u, Properties p) { return new DriverPropertyInfo[0]; }
            public int getMajorVersion() { return 1; }
            public int getMinorVersion() { return 0; }
            public boolean jdbcCompliant() { return false; }
            public Logger getParentLogger() throws SQLFeatureNotSupportedException {
                throw new SQLFeatureNotSupportedException();
            }
        };
    }

    // ------------------------------------------------------ mini-interpretador SQL
    private List<Map<String, String>> executar(String sql, Map<Integer, String> params) throws SQLException {
        sqlExecutados.add(sql);
        if (falharAoConsultar) throw new SQLException("Simulação: falha de comunicação com o banco");
        Parser p = new Parser(tokenizar(sql), params);
        p.esperar("SELECT");
        List<String> cols = new ArrayList<>();
        do { cols.add(p.identificador()); } while (p.aceitar(","));
        p.esperar("FROM");
        String tabela = p.identificador();
        if (!tabela.equals("usuarios")) throw erroSintaxe("tabela desconhecida " + tabela);
        p.esperar("WHERE");
        No cond = p.expr();
        if (!p.fim()) throw erroSintaxe("próximo a '" + p.atual() + "'");
        List<Map<String, String>> res = new ArrayList<>();
        for (Map<String, String> linha : linhas) {
            if (cond.avaliar(linha)) {
                Map<String, String> proj = new LinkedHashMap<>();
                for (String c : cols) {
                    if (!linha.containsKey(c)) throw new SQLException("Unknown column '" + c + "'");
                    proj.put(c, linha.get(c));
                }
                res.add(proj);
            }
        }
        return res;
    }

    static SQLException erroSintaxe(String det) {
        return new SQLException("You have an error in your SQL syntax: " + det, "42000");
    }

    private static List<String> tokenizar(String s) throws SQLException {
        List<String> t = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '-' && i + 1 < s.length() && s.charAt(i + 1) == '-') break; // comentário até o fim
            if (c == '\'') {
                StringBuilder sb = new StringBuilder("'");
                i++;
                boolean fechou = false;
                while (i < s.length()) {
                    char d = s.charAt(i);
                    if (d == '\'') {
                        if (i + 1 < s.length() && s.charAt(i + 1) == '\'') { sb.append('\''); i += 2; continue; }
                        fechou = true; i++; break;
                    }
                    sb.append(d); i++;
                }
                if (!fechou) throw erroSintaxe("literal de texto não terminado");
                t.add(sb.toString());
                continue;
            }
            if (Character.isLetterOrDigit(c) || c == '_') {
                int j = i;
                while (j < s.length() && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_')) j++;
                t.add(s.substring(i, j));
                i = j;
                continue;
            }
            if ("=,?*".indexOf(c) >= 0) { t.add(String.valueOf(c)); i++; continue; }
            throw erroSintaxe("caractere inesperado '" + c + "'");
        }
        return t;
    }

    interface No { boolean avaliar(Map<String, String> l); }
    interface Operando { String valor(Map<String, String> l); }

    private static final class Parser {
        final List<String> t; final Map<Integer, String> params; int pos = 0; int idxParam = 0;
        Parser(List<String> t, Map<Integer, String> params) { this.t = t; this.params = params; }
        boolean fim() { return pos >= t.size(); }
        String atual() { return fim() ? "<fim>" : t.get(pos); }
        boolean aceitar(String s) { if (!fim() && t.get(pos).equalsIgnoreCase(s)) { pos++; return true; } return false; }
        void esperar(String s) throws SQLException { if (!aceitar(s)) throw erroSintaxe("esperado " + s + ", obtido " + atual()); }
        String identificador() throws SQLException {
            String a = atual();
            if (fim() || a.startsWith("'") || !Character.isLetter(a.charAt(0))) throw erroSintaxe("identificador esperado: " + a);
            pos++; return a;
        }
        No expr() throws SQLException {
            No e = termo();
            while (aceitar("OR")) { No a = e, b = termo(); e = l -> a.avaliar(l) || b.avaliar(l); }
            return e;
        }
        No termo() throws SQLException {
            No e = comparacao();
            while (aceitar("AND")) { No a = e, b = comparacao(); e = l -> a.avaliar(l) && b.avaliar(l); }
            return e;
        }
        No comparacao() throws SQLException {
            Operando a = operando(); esperar("="); Operando b = operando();
            return l -> { String x = a.valor(l), y = b.valor(l); return x != null && x.equals(y); };
        }
        Operando operando() throws SQLException {
            String a = atual();
            if (fim()) throw erroSintaxe("operando esperado");
            pos++;
            if (a.startsWith("'")) { String v = a.substring(1); return l -> v; }
            if (a.equals("?")) {
                int i = ++idxParam;
                if (!params.containsKey(i)) throw new SQLException("Parâmetro " + i + " não definido");
                String v = params.get(i); return l -> v;   // valor ligado: nunca vira SQL
            }
            if (Character.isDigit(a.charAt(0))) return l -> a;
            return l -> {
                if (!l.containsKey(a)) throw new IllegalStateException("Unknown column " + a);
                return l.get(a);
            };
        }
    }
}
