import java.util.*;
import java.util.regex.*;

public class AnalizadorSemantico {

    // Definiciones de tu lenguaje como Pattern
    private static final Pattern TIPO_DATO = Pattern.compile("(bibidi|babidi|buu)");
    private static final Pattern IDENTIFICADOR = Pattern.compile("#[0-9]+[A-Z]+[a-z0-9]*\\$");
    private static final Pattern CONST_ENTERO = Pattern.compile("[0-9]+");
    private static final Pattern CONST_REAL = Pattern.compile("[0-9]+\\.[0-9]+");
    private static final Pattern CONST_CADENA = Pattern.compile("\"[^\"]*\"");

    // Palabras reservadas
    private static final Pattern RESERVADAS = Pattern.compile("(do|while|if|else)");

    // Operadores y símbolos
    private static final Pattern SIMBOLOS = Pattern.compile("[,;=+\\-*/%^(){}\\[\\]<>]");

    // Token general → combina todo lo anterior
    private static final Pattern TOKEN = Pattern.compile(
            TIPO_DATO.pattern() + "|" +
            IDENTIFICADOR.pattern() + "|" +
            CONST_REAL.pattern() + "|" +
            CONST_ENTERO.pattern() + "|" +
            CONST_CADENA.pattern() + "|" +
            RESERVADAS.pattern() + "|" +
            SIMBOLOS.pattern()
    );

    // Tablas
    private static final Map<String, String> tablaSimbolos = new LinkedHashMap<>();
    private static final List<String[]> tablaErrores = new ArrayList<>();
    private static int contadorErrores = 1;

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        System.out.println("=== Analizador Semántico con do-while ===");
        System.out.println("Escribe tu código (termina con línea vacía):");

        StringBuilder codigo = new StringBuilder();
        while (true) {
            String linea = sc.nextLine();
            if (linea.isEmpty()) break;
            codigo.append(linea).append("\n");
        }

        analizar(codigo.toString());
        mostrarTablas();
    }

    // Analizar el código línea por línea
    public static void analizar(String codigo) {
        String[] lineas = codigo.split("\\n");
        int renglon = 1;

        for (String linea : lineas) {
            linea = linea.trim();
            if (linea.isEmpty()) {
                renglon++;
                continue;
            }

            Matcher matcher = TOKEN.matcher(linea);
            String tipoActual = null; // guarda el tipo de dato en contexto
            List<String> tokensLinea = new ArrayList<>();

            while (matcher.find()) {
                String token = matcher.group();
                tokensLinea.add(token);

                if (TIPO_DATO.matcher(token).matches()) {
                    tablaSimbolos.putIfAbsent(token, ""); // Tipo de dato → vacío
                    tipoActual = token; // recordar este tipo para asignarlo a los IDs
                }
                else if (IDENTIFICADOR.matcher(token).matches()) {
                    String ya = tablaSimbolos.get(token);
                    if (ya == null) {
                        tablaSimbolos.put(token, (tipoActual != null) ? tipoActual : "");
                    } else {
                        // Sólo considerar duplicidad dentro de una declaración (tipoActual != null)
                        if (tipoActual != null) {
                            // Si ya existe con cualquier tipo (mismo u otro), es duplicidad
                            agregarError(token, renglon, "Duplicidad de variable");
                        }
                    }
                }
                else if (CONST_ENTERO.matcher(token).matches()) {
                    tablaSimbolos.putIfAbsent(token, "bibidi");
                }
                else if (CONST_REAL.matcher(token).matches()) {
                    tablaSimbolos.putIfAbsent(token, "babidi");
                }
                else if (CONST_CADENA.matcher(token).matches()) {
                    tablaSimbolos.putIfAbsent(token, "buu");
                }
                else if (RESERVADAS.matcher(token).matches()) {
                    tablaSimbolos.putIfAbsent(token, ""); // Palabra reservada → vacío
                }
                else if (SIMBOLOS.matcher(token).matches()) {
                    tablaSimbolos.putIfAbsent(token, ""); // Símbolos → vacío
                }
            }

            // Comprobaciones semánticas básicas de asignación y expresiones
            realizarChequeosSemanticosBasicos(tokensLinea, renglon);

            renglon++;
        }
    }

    private static void realizarChequeosSemanticosBasicos(List<String> tokens, int renglon) {
        if (tokens.isEmpty()) return;

        for (int i = 0; i < tokens.size(); i++) {
            String tk = tokens.get(i);
            if ("=".equals(tk)) {
                // Buscar LHS identificador inmediato a la izquierda
                String lhsId = null;
                for (int j = i - 1; j >= 0; j--) {
                    if (IDENTIFICADOR.matcher(tokens.get(j)).matches()) {
                        lhsId = tokens.get(j);
                        break;
                    } else if (!SIMBOLOS.matcher(tokens.get(j)).matches() && !TIPO_DATO.matcher(tokens.get(j)).matches()) {
                        break; // algo que no es ID ni símbolo antes del '='
                    }
                }

                if (lhsId == null) {
                    // No reportar otros tipos de errores
                    continue;
                }

                String lhsTipo = tablaSimbolos.getOrDefault(lhsId, "");
                if (lhsTipo == null || lhsTipo.isEmpty()) {
                    agregarError(lhsId, renglon, "Variable indefinida");
                }

                // Tomar expresión a la derecha hasta ';' o fin
                int fin = tokens.size();
                for (int k = i + 1; k < tokens.size(); k++) {
                    if (";".equals(tokens.get(k))) { fin = k; break; }
                }

                String exprTipo = evaluarExpresionTipo(tokens.subList(i + 1, fin), renglon);

                // Reglas de compatibilidad de asignación
                if (exprTipo == null || exprTipo.isEmpty() || lhsTipo == null || lhsTipo.isEmpty()) {
                    // Si no se puede determinar, ya se habrá reportado algún error
                    continue;
                }

                boolean compatible = false;
                if ("bibidi".equals(lhsTipo)) {
                    compatible = "bibidi".equals(exprTipo);
                } else if ("babidi".equals(lhsTipo)) {
                    compatible = "babidi".equals(exprTipo) || "bibidi".equals(exprTipo);
                } else if ("buu".equals(lhsTipo)) {
                    compatible = "buu".equals(exprTipo);
                }

                if (!compatible) {
                    String ofensivo = encontrarOperandoIncompatible(tokens.subList(i + 1, fin), lhsTipo, renglon);
                    agregarError(ofensivo != null ? ofensivo : "=", renglon, "Incompatibilidad de tipo, (" + lhsTipo + ")");
                }
            }
        }
    }

    private static String evaluarExpresionTipo(List<String> exprTokens, int renglon) {
        if (exprTokens.isEmpty()) return "";

        String actualTipo = null;
        String operadorPendiente = null;

        for (int i = 0; i < exprTokens.size(); i++) {
            String tk = exprTokens.get(i);
            if ("(".equals(tk) || ")".equals(tk) || ",".equals(tk)) {
                continue; // ignorar paréntesis y comas simples
            }

            if (esOperador(tk)) {
                // No reportar errores por operadores; solo inferir tipo
                operadorPendiente = tk;
                continue;
            }

            // Debe ser operando
            String tipoTk = resolverTipoToken(tk, renglon);
            if (tipoTk.isEmpty()) {
                // Si está vacío, o ya fue reportado como variable indefinida, solo continuar
                continue;
            }

            if (actualTipo == null) {
                actualTipo = tipoTk;
            } else if (operadorPendiente != null) {
                String resultado = combinarTipos(actualTipo, operadorPendiente, tipoTk, renglon);
                if (resultado.isEmpty()) {
                    // ya se reportó un error; intentar continuar usando el tipo más permisivo
                    resultado = ("buu".equals(actualTipo) || "buu".equals(tipoTk)) ? "buu" :
                            (("babidi".equals(actualTipo) || "babidi".equals(tipoTk)) ? "babidi" : "bibidi");
                }
                actualTipo = resultado;
                operadorPendiente = null;
            } else {
                // Dos operandos consecutivos: no reportar, continuar
            }
        }

        return (actualTipo == null) ? "" : actualTipo;
    }

    private static boolean esOperador(String tk) {
        return "+".equals(tk) || "-".equals(tk) || "*".equals(tk) || "/".equals(tk);
    }

    private static String resolverTipoToken(String tk, int renglon) {
        if (CONST_CADENA.matcher(tk).matches()) return "buu";
        if (CONST_REAL.matcher(tk).matches()) return "babidi";
        if (CONST_ENTERO.matcher(tk).matches()) return "bibidi";
        if (IDENTIFICADOR.matcher(tk).matches()) {
            String t = tablaSimbolos.getOrDefault(tk, "");
            if (t == null || t.isEmpty()) {
                agregarError(tk, renglon, "Variable indefinida");
                return "";
            }
            return t;
        }
        return "";
    }

    private static String combinarTipos(String left, String op, String right, int renglon) {
        // Reglas para cadenas
        if ("buu".equals(left) || "buu".equals(right)) {
            if (!"buu".equals(left) || !"buu".equals(right)) {
                return ""; // mezcla buu con no-buu no permitida
            }
            if (!"+".equals(op) && !"-".equals(op)) {
                return ""; // operadores no permitidos para buu
            }
            return "buu";
        }

        // Reglas para numéricos (bibidi y babidi)
        if ("/".equals(op)) {
            if ("bibidi".equals(left) && "bibidi".equals(right)) {
                return ""; // '/' no permitido entre dos bibidi
            }
            // si alguno es babidi, permitido
        } else if (!"+".equals(op) && !"-".equals(op) && !"*".equals(op)) {
            return ""; // operador desconocido/no permitido
        }

        // Resultado numérico: si alguno es babidi -> babidi, si no -> bibidi
        return ("babidi".equals(left) || "babidi".equals(right)) ? "babidi" : "bibidi";
    }

    private static String encontrarOperandoIncompatible(List<String> rhsTokens, String lhsTipo, int renglon) {
        for (String tk : rhsTokens) {
            if (esOperador(tk) || "(".equals(tk) || ")".equals(tk) || ",".equals(tk) || ";".equals(tk)) continue;
            String tipoTk = resolverTipoToken(tk, renglon);
            if (tipoTk.isEmpty()) continue;
            if (!esAsignable(lhsTipo, tipoTk)) {
                return tk;
            }
        }
        return null;
    }

    private static boolean esAsignable(String lhsTipo, String rhsTipo) {
        if ("bibidi".equals(lhsTipo)) return "bibidi".equals(rhsTipo);
        if ("babidi".equals(lhsTipo)) return "bibidi".equals(rhsTipo) || "babidi".equals(rhsTipo);
        if ("buu".equals(lhsTipo)) return "buu".equals(rhsTipo);
        return false;
    }

    private static void agregarError(String lexema, int renglon, String descripcion) {
        String token = "ErrSem" + contadorErrores++;
        tablaErrores.add(new String[]{token, lexema, String.valueOf(renglon), descripcion});
    }

    // Mostrar tablas
    public static void mostrarTablas() {
        System.out.println("\n=== TABLA DE ERRORES ===");
        System.out.printf("%-8s %-12s %-8s %-30s%n", "Token", "Lexema", "Renglón", "Descripción");
        for (String[] e : tablaErrores) {
            System.out.printf("%-8s %-12s %-8s %-30s%n", e[0], e[1], e[2], e[3]);
        }

        System.out.println("\n=== TABLA DE SÍMBOLOS ===");
        System.out.printf("%-15s %-20s%n", "Lexema", "Tipo de dato");
        for (Map.Entry<String, String> entry : tablaSimbolos.entrySet()) {
            System.out.printf("%-15s %-20s%n", entry.getKey(), entry.getValue());
        }
    }

    // Accesores para GUI
    public static List<String[]> getTablaErrores() {
        return new ArrayList<>(tablaErrores);
    }

    public static List<String[]> getTablaSimbolosComoFilas() {
        List<String[]> filas = new ArrayList<>();
        for (Map.Entry<String, String> e : tablaSimbolos.entrySet()) {
            filas.add(new String[]{e.getKey(), e.getValue()});
        }
        return filas;
    }

    public static void limpiarTablas() {
        tablaErrores.clear();
        tablaSimbolos.clear();
        contadorErrores = 1;
    }
}