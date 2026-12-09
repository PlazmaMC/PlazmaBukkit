package kr.alpha93.equations;

import java.util.Arrays;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

sealed interface Operator {

    int precedence();

    enum Infix implements Operator {
        ADD("+", 1, false, Node.Add::new),
        SUBTRACT("-", 1, false, Node.Subtract::new),
        MULTIPLY("*", 2, false, Node.Multiply::new),
        DIVIDE("/", 2, false, Node.Divide::new),
        REMAINDER("%", 2, false, Node.Remainder::new),
        POWER("**", 4, true, Node.Power::new);

        private static final Map<String, Infix> BY_SYMBOL = Arrays.stream(values())
                .collect(Collectors.toUnmodifiableMap(Infix::symbol, Function.identity()));

        private final String symbol;
        private final int precedence;
        private final boolean rightAssociative;
        private final BinaryOperator<Node> factory;

        Infix(final String symbol, final int precedence, final boolean rightAssociative,
                final BinaryOperator<Node> factory) {
            this.symbol = symbol;
            this.precedence = precedence;
            this.rightAssociative = rightAssociative;
            this.factory = factory;
        }

        static @Nullable Infix of(final String symbol) {
            return BY_SYMBOL.get(symbol);
        }

        String symbol() {
            return symbol;
        }

        @Override
        public int precedence() {
            return precedence;
        }

        boolean rightAssociative() {
            return rightAssociative;
        }

        Node create(final Node left, final Node right) {
            return factory.apply(left, right);
        }
    }

    enum Prefix implements Operator {
        NEGATE("-", 3, Node.Negate::new);

        private static final Map<String, Prefix> BY_SYMBOL = Arrays.stream(values())
                .collect(Collectors.toUnmodifiableMap(Prefix::symbol, Function.identity()));

        private final String symbol;
        private final int precedence;
        private final UnaryOperator<Node> factory;

        Prefix(final String symbol, final int precedence, final UnaryOperator<Node> factory) {
            this.symbol = symbol;
            this.precedence = precedence;
            this.factory = factory;
        }

        static @Nullable Prefix of(final String symbol) {
            return BY_SYMBOL.get(symbol);
        }

        String symbol() {
            return symbol;
        }

        @Override
        public int precedence() {
            return precedence;
        }

        Node create(final Node operand) {
            return factory.apply(operand);
        }
    }

    enum Group implements Operator {
        OPEN;

        // INTENDED: the lowest precedence keeps the marker on the stack until the matching ')' arrives.
        @Override
        public int precedence() {
            return 0;
        }
    }
}
