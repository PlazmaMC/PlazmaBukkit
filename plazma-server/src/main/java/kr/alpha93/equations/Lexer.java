package kr.alpha93.equations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

final class Lexer {

    record Token(Kind kind, String text, int position) {

        enum Kind {
            NUMBER, IDENTIFIER, OPERATOR, LEFT_PAREN, RIGHT_PAREN
        }
    }

    private static final List<String> OPERATOR_SYMBOLS_LONGEST_FIRST = Stream.concat(
                    Arrays.stream(Operator.Infix.values()).map(Operator.Infix::symbol),
                    Arrays.stream(Operator.Prefix.values()).map(Operator.Prefix::symbol))
            .distinct()
            .sorted(Comparator.comparingInt(String::length).reversed())
            .toList();

    private Lexer() {
    }

    static List<Token> tokenize(final String source) {
        final List<Token> tokens = new ArrayList<>();
        int position = 0;
        while (position < source.length()) {
            if (Character.isWhitespace(source.charAt(position))) {
                position++;
            } else {
                final Token token = read(source, position);
                tokens.add(token);
                position += token.text().length();
            }
        }
        return tokens;
    }

    private static Token read(final String source, final int start) {
        final char first = source.charAt(start);
        if (first == '(') {
            return new Token(Token.Kind.LEFT_PAREN, "(", start);
        }
        if (first == ')') {
            return new Token(Token.Kind.RIGHT_PAREN, ")", start);
        }
        if (isDigit(first) || first == '.' && start + 1 < source.length() && isDigit(source.charAt(start + 1))) {
            return new Token(Token.Kind.NUMBER, source.substring(start, numberEnd(source, start)), start);
        }
        if (Character.isLetter(first) || first == '_') {
            return new Token(Token.Kind.IDENTIFIER, source.substring(start, identifierEnd(source, start)), start);
        }
        for (final String symbol : OPERATOR_SYMBOLS_LONGEST_FIRST) {
            if (source.startsWith(symbol, start)) {
                return new Token(Token.Kind.OPERATOR, symbol, start);
            }
        }
        throw new IllegalArgumentException("unexpected character '" + first + "' at " + start);
    }

    private static int numberEnd(final String source, final int start) {
        int end = digitsEnd(source, start);
        if (end < source.length() && source.charAt(end) == '.') {
            end = digitsEnd(source, end + 1);
        }
        if (end < source.length() && (source.charAt(end) == 'e' || source.charAt(end) == 'E')) {
            int exponent = end + 1;
            if (exponent < source.length() && (source.charAt(exponent) == '+' || source.charAt(exponent) == '-')) {
                exponent++;
            }
            final int exponentEnd = digitsEnd(source, exponent);
            if (exponentEnd > exponent) {
                end = exponentEnd;
            }
        }
        return end;
    }

    private static int digitsEnd(final String source, final int start) {
        int end = start;
        while (end < source.length() && isDigit(source.charAt(end))) {
            end++;
        }
        return end;
    }

    private static int identifierEnd(final String source, final int start) {
        int end = start;
        while (end < source.length() && (Character.isLetterOrDigit(source.charAt(end)) || source.charAt(end) == '_')) {
            end++;
        }
        return end;
    }

    private static boolean isDigit(final char c) {
        return c >= '0' && c <= '9';
    }
}
