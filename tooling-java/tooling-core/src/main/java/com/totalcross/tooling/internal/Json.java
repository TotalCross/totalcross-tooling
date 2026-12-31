// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.internal;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared reader for tooling descriptors. Not part of the project model API.
 * @hidden
 */
public final class Json {
  private final String source;
  private int index;

  private Json(String source) {
    this.source = source;
    if (source.startsWith("\uFEFF")) index++;
  }

  public static Map<String, Object> readObject(String source) {
    Json reader = new Json(source);
    var result = reader.object(0);
    reader.skip();
    if (reader.index != source.length()) throw reader.invalid("trailing input");
    return result;
  }

  public static List<String> strings(Map<String, Object> object, String key) {
    if (!(object.get(key) instanceof List<?> list) || !list.stream().allMatch(String.class::isInstance)) {
      throw new IllegalArgumentException("expected an array of strings for " + key);
    }
    return list.stream().map(String.class::cast).toList();
  }

  private Object next(int depth) {
    if (depth > 128) throw invalid("too deeply nested");
    skip();
    if (index >= source.length()) throw invalid("expected value");
    return switch (source.charAt(index)) {
      case '{' -> object(depth);
      case '[' -> array(depth);
      case '"' -> string();
      case 't' -> literal("true", true);
      case 'f' -> literal("false", false);
      case 'n' -> literal("null", null);
      default -> number();
    };
  }

  private Map<String, Object> object(int depth) {
    expect('{');
    Map<String, Object> result = new LinkedHashMap<>();
    if (take('}')) return result;
    do {
      String key = string();
      if (result.containsKey(key)) throw invalid("duplicate object key");
      expect(':');
      result.put(key, next(depth + 1));
    } while (take(','));
    expect('}');
    return result;
  }

  private List<Object> array(int depth) {
    expect('[');
    List<Object> result = new ArrayList<>();
    if (take(']')) return result;
    do {
      result.add(next(depth + 1));
    } while (take(','));
    expect(']');
    return result;
  }

  private String string() {
    expect('"');
    StringBuilder result = new StringBuilder();
    while (index < source.length()) {
      char c = source.charAt(index++);
      if (c == '"') {
        String text = result.toString();
        validatePairs(text);
        return text;
      }
      if (c < 32) throw invalid("unescaped control character");
      if (c != '\\') {
        result.append(c);
        continue;
      }
      if (index == source.length()) throw invalid("unfinished escape");
      char escaped = source.charAt(index++);
      result.append(switch (escaped) {
        case '"', '\\', '/' -> escaped;
        case 'b' -> '\b';
        case 'f' -> '\f';
        case 'n' -> '\n';
        case 'r' -> '\r';
        case 't' -> '\t';
        case 'u' -> unicodeUnit();
        default -> throw invalid("unknown escape");
      });
    }
    throw invalid("unterminated string");
  }

  private char unicodeUnit() {
    int value = 0;
    for (int i = 0; i < 4; i++) {
      if (index == source.length()) throw invalid("short Unicode escape");
      char c = source.charAt(index++);
      int hex = Character.digit(c, 16);
      if (c > 127 || hex < 0) throw invalid("invalid Unicode escape");
      value = value * 16 + hex;
    }
    return (char) value;
  }

  private static void validatePairs(String value) {
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (!Character.isSurrogate(c)) continue;
      if (++i == value.length() || !Character.isSurrogatePair(c, value.charAt(i))) {
        throw new IllegalArgumentException("unpaired surrogate in JSON string");
      }
    }
  }

  public static String escape(String value) {
    validatePairs(value);
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '"', '\\' -> out.append('\\').append(c);
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> {
          if (c < 32) out.append(String.format("\\u%04x", (int) c));
          else out.append(c);
        }
      }
    }
    return out.toString();
  }

  private Object literal(String text, Object value) {
    if (!source.startsWith(text, index)) throw invalid("invalid literal");
    index += text.length();
    return value;
  }

  private BigDecimal number() {
    int start = index;
    consume('-');
    if (!consume('0')) digits();
    if (consume('.')) digits();
    if (consume('e') || consume('E')) {
      if (!consume('+')) consume('-');
      digits();
    }
    try {
      return new BigDecimal(source.substring(start, index));
    } catch (NumberFormatException e) {
      throw invalid("invalid number");
    }
  }

  private void digits() {
    int start = index;
    while (index < source.length() && source.charAt(index) >= '0' && source.charAt(index) <= '9') index++;
    if (start == index) throw invalid("expected digit");
  }

  private boolean consume(char token) {
    if (index == source.length() || source.charAt(index) != token) return false;
    index++;
    return true;
  }

  private void skip() {
    while (index < source.length() && " \t\r\n".indexOf(source.charAt(index)) >= 0) index++;
  }

  private boolean take(char token) {
    skip();
    return consume(token);
  }

  private void expect(char token) {
    if (!take(token)) throw invalid("expected '" + token + "'");
  }

  private IllegalArgumentException invalid(String message) {
    return new IllegalArgumentException("invalid JSON at offset " + index + " (" + message + ")");
  }
}
