package id.pengingat.monev.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser JSON mini (tanpa dependensi) supaya logika deteksi bisa diuji di JVM biasa.
 * Hasil: Map&lt;String,Object&gt;, List&lt;Object&gt;, String, Double, Boolean, atau null.
 */
public final class Json {
    private final String s;
    private int i;
    private int depth;

    private Json(String s) { this.s = s; }

    /** @return objek hasil parse, atau melempar IllegalArgumentException bila bukan JSON valid. */
    public static Object parse(String text) {
        if (text == null) throw new IllegalArgumentException("null");
        Json p = new Json(text);
        p.ws();
        Object v = p.value();
        p.ws();
        if (p.i != p.s.length()) throw new IllegalArgumentException("sisa karakter di posisi " + p.i);
        return v;
    }

    /** Parse yang tidak pernah melempar; mengembalikan null bila gagal. */
    public static Object tryParse(String text) {
        try { return parse(text); } catch (RuntimeException e) { return null; }
    }

    private void ws() {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t' || c == '﻿') i++; else break;
        }
    }

    private Object value() {
        if (i >= s.length()) throw new IllegalArgumentException("akhir tak terduga");
        if (++depth > 64) throw new IllegalArgumentException("terlalu dalam");
        try {
            char c = s.charAt(i);
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            return number();
        } finally {
            depth--;
        }
    }

    private Map<String, Object> object() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        i++;
        ws();
        if (peek() == '}') { i++; return m; }
        while (true) {
            ws();
            if (peek() != '"') throw new IllegalArgumentException("kunci harus string di " + i);
            String k = string();
            ws();
            if (peek() != ':') throw new IllegalArgumentException("butuh ':' di " + i);
            i++;
            ws();
            m.put(k, value());
            ws();
            char c = peek();
            if (c == ',') { i++; continue; }
            if (c == '}') { i++; return m; }
            throw new IllegalArgumentException("butuh ',' atau '}' di " + i);
        }
    }

    private List<Object> array() {
        List<Object> a = new ArrayList<Object>();
        i++;
        ws();
        if (peek() == ']') { i++; return a; }
        while (true) {
            ws();
            a.add(value());
            ws();
            char c = peek();
            if (c == ',') { i++; continue; }
            if (c == ']') { i++; return a; }
            throw new IllegalArgumentException("butuh ',' atau ']' di " + i);
        }
    }

    private char peek() {
        if (i >= s.length()) throw new IllegalArgumentException("akhir tak terduga");
        return s.charAt(i);
    }

    private String string() {
        StringBuilder b = new StringBuilder();
        i++;
        while (true) {
            if (i >= s.length()) throw new IllegalArgumentException("string tak ditutup");
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) throw new IllegalArgumentException("escape terpotong");
            char e = s.charAt(i++);
            switch (e) {
                case 'n': b.append('\n'); break;
                case 't': b.append('\t'); break;
                case 'r': b.append('\r'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'u':
                    if (i + 4 > s.length()) throw new IllegalArgumentException("\\u terpotong");
                    b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                    break;
                default: b.append(e);
            }
        }
    }

    private Object number() {
        int st = i;
        while (i < s.length()) {
            char c = s.charAt(i);
            if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') i++; else break;
        }
        if (st == i) throw new IllegalArgumentException("nilai tak dikenal di " + st);
        return Double.valueOf(s.substring(st, i));
    }

    /** Escape string untuk ditaruh di dalam literal JSON/JS. */
    public static String quote(String v) {
        if (v == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (int k = 0; k < v.length(); k++) {
            char c = v.charAt(k);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20 || c == ' ' || c == ' ') b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
