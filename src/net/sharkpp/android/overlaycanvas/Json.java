package net.sharkpp.android.overlaycanvas;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON reader/writer (Map / List / String / Double / Boolean / null).
 * Kept dependency-free so the model can be unit-tested on a plain JVM,
 * where android.jar's org.json stubs throw.
 */
public final class Json {
    private Json() {}

    // ---------------------------------------------------------------- write

    public static String write(Object value) {
        StringBuilder sb = new StringBuilder();
        writeValue(sb, value, 0);
        return sb.toString();
    }

    private static void writeValue(StringBuilder sb, Object v, int depth) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            writeString(sb, (String) v);
        } else if (v instanceof Boolean) {
            sb.append(v.toString());
        } else if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) {
                sb.append(Long.toString((long) d));
            } else {
                sb.append(Double.toString(d));
            }
        } else if (v instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) v;
            if (m.isEmpty()) { sb.append("{}"); return; }
            sb.append("{\n");
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) sb.append(",\n");
                first = false;
                indent(sb, depth + 1);
                writeString(sb, String.valueOf(e.getKey()));
                sb.append(": ");
                writeValue(sb, e.getValue(), depth + 1);
            }
            sb.append("\n");
            indent(sb, depth);
            sb.append("}");
        } else if (v instanceof List) {
            List<?> list = (List<?>) v;
            if (list.isEmpty()) { sb.append("[]"); return; }
            // Short scalar lists stay on one line (formats, package names).
            boolean scalars = true;
            for (Object o : list) {
                if (o instanceof Map || o instanceof List) { scalars = false; break; }
            }
            if (scalars) {
                sb.append("[");
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) sb.append(", ");
                    writeValue(sb, list.get(i), depth);
                }
                sb.append("]");
                return;
            }
            sb.append("[\n");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",\n");
                indent(sb, depth + 1);
                writeValue(sb, list.get(i), depth + 1);
            }
            sb.append("\n");
            indent(sb, depth);
            sb.append("]");
        } else {
            writeString(sb, String.valueOf(v));
        }
    }

    private static void indent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) sb.append("  ");
    }

    private static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    // ----------------------------------------------------------------- read

    public static Object parse(String text) {
        Parser p = new Parser(text == null ? "" : text);
        Object v = p.value();
        p.ws();
        if (!p.end()) throw new IllegalArgumentException("JSONの末尾に余分な文字があります");
        return v;
    }

    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) { this.s = s; }

        boolean end() { return i >= s.length(); }

        void ws() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') i++;
                else break;
            }
        }

        private char peek() {
            ws();
            if (end()) throw new IllegalArgumentException("JSONが途中で終わっています");
            return s.charAt(i);
        }

        Object value() {
            char c = peek();
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (c == 't') { literal("true"); return Boolean.TRUE; }
            if (c == 'f') { literal("false"); return Boolean.FALSE; }
            if (c == 'n') { literal("null"); return null; }
            return number();
        }

        private void literal(String lit) {
            if (!s.startsWith(lit, i)) throw new IllegalArgumentException("不正なJSONです: " + lit);
            i += lit.length();
        }

        private Map<String, Object> object() {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            i++; // {
            if (peek() == '}') { i++; return m; }
            while (true) {
                String key = string();
                if (peek() != ':') throw new IllegalArgumentException("JSONに ':' がありません");
                i++;
                m.put(key, value());
                char c = peek();
                if (c == ',') { i++; continue; }
                if (c == '}') { i++; return m; }
                throw new IllegalArgumentException("JSONオブジェクトの区切りが不正です");
            }
        }

        private List<Object> array() {
            List<Object> list = new ArrayList<Object>();
            i++; // [
            if (peek() == ']') { i++; return list; }
            while (true) {
                list.add(value());
                char c = peek();
                if (c == ',') { i++; continue; }
                if (c == ']') { i++; return list; }
                throw new IllegalArgumentException("JSON配列の区切りが不正です");
            }
        }

        private String string() {
            if (peek() != '"') throw new IllegalArgumentException("JSON文字列が期待されました");
            i++;
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (i >= s.length()) break;
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'u':
                            if (i + 4 > s.length()) throw new IllegalArgumentException("不正な\\uエスケープ");
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("不正なエスケープ: \\" + e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("JSON文字列が閉じていません");
        }

        private Double number() {
            int start = i;
            while (i < s.length() && "-+0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            if (start == i) throw new IllegalArgumentException("不正なJSON値です");
            return Double.valueOf(s.substring(start, i));
        }
    }

    // -------------------------------------------------------------- helpers

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object o) {
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<String, Object>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> asList(Object o) {
        return o instanceof List ? (List<Object>) o : new ArrayList<Object>();
    }

    public static String str(Map<String, Object> m, String key, String def) {
        Object v = m.get(key);
        return v instanceof String ? (String) v : def;
    }

    public static int num(Map<String, Object> m, String key, int def) {
        Object v = m.get(key);
        return v instanceof Number ? (int) Math.round(((Number) v).doubleValue()) : def;
    }

    public static boolean bool(Map<String, Object> m, String key, boolean def) {
        Object v = m.get(key);
        return v instanceof Boolean ? (Boolean) v : def;
    }
}
