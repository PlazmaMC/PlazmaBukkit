package kr.alpha93.equations;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;

final class Parser {

    private static final double[] NO_VARIABLES = new double[0];

    private final Map<String, Integer> slots;
    private final Deque<Node> operands = new ArrayDeque<>();
    private final Deque<Operator> operators = new ArrayDeque<>();

    private Parser(final Map<String, Integer> slots) {
        this.slots = slots;
    }

    static Node parse(final String source, final Map<String, Integer> slots) {
        return new Parser(slots).run(Lexer.tokenize(source));
    }

    private Node run(final List<Lexer.Token> tokens) {
        boolean expectOperand = true;
        for (final Lexer.Token token : tokens) {
            expectOperand = expectOperand ? readOperand(token) : readOperator(token);
        }
        if (expectOperand) {
            throw new IllegalArgumentException("unexpected end of expression");
        }
        while (!operators.isEmpty()) {
            final Operator operator = operators.pop();
            if (operator == Operator.Group.OPEN) {
                throw new IllegalArgumentException("unmatched '('");
            }
            reduce(operator);
        }
        return operands.pop();
    }

    /** Returns whether an operand is expected after the token. */
    private boolean readOperand(final Lexer.Token token) {
        return switch (token.kind()) {
            case NUMBER -> {
                operands.push(new Node.Constant(Double.parseDouble(token.text())));
                yield false;
            }
            case IDENTIFIER -> {
                operands.push(variable(token));
                yield false;
            }
            case LEFT_PAREN -> {
                operators.push(Operator.Group.OPEN);
                yield true;
            }
            case OPERATOR -> {
                final var prefix = Operator.Prefix.of(token.text());
                if (prefix == null) {
                    throw unexpected(token);
                }
                operators.push(prefix);
                yield true;
            }
            case RIGHT_PAREN -> throw unexpected(token);
        };
    }

    /** Returns whether an operand is expected after the token. */
    private boolean readOperator(final Lexer.Token token) {
        return switch (token.kind()) {
            case OPERATOR -> {
                final var infix = Operator.Infix.of(token.text());
                if (infix == null) {
                    throw unexpected(token);
                }
                while (!operators.isEmpty() && takesPrecedence(operators.peek(), infix)) {
                    reduce(operators.pop());
                }
                operators.push(infix);
                yield true;
            }
            case RIGHT_PAREN -> {
                closeGroup(token);
                yield false;
            }
            case NUMBER, IDENTIFIER, LEFT_PAREN -> throw unexpected(token);
        };
    }

    private void closeGroup(final Lexer.Token token) {
        while (!operators.isEmpty() && operators.peek() != Operator.Group.OPEN) {
            reduce(operators.pop());
        }
        if (operators.isEmpty()) {
            throw new IllegalArgumentException("unmatched ')' at " + token.position());
        }
        operators.pop();
    }

    private void reduce(final Operator operator) {
        switch (operator) {
            case final Operator.Infix infix -> {
                final Node right = operands.pop();
                final Node left = operands.pop();
                final boolean constant = left instanceof Node.Constant && right instanceof Node.Constant;
                operands.push(foldIf(constant, infix.create(left, right)));
            }
            case final Operator.Prefix prefix -> {
                final Node operand = operands.pop();
                operands.push(foldIf(operand instanceof Node.Constant, prefix.create(operand)));
            }
            case Operator.Group.OPEN -> throw new IllegalStateException("group marker cannot be reduced");
        }
    }

    private Node variable(final Lexer.Token token) {
        final Integer slot = slots.get(token.text());
        if (slot == null) {
            throw new IllegalArgumentException("unknown variable '" + token.text() + "' at " + token.position());
        }
        return new Node.Variable(slot);
    }

    private static boolean takesPrecedence(final Operator top, final Operator.Infix incoming) {
        return top.precedence() > incoming.precedence()
                || top.precedence() == incoming.precedence() && !incoming.rightAssociative();
    }

    private static Node foldIf(final boolean constant, final Node node) {
        return constant ? new Node.Constant(node.eval(NO_VARIABLES)) : node;
    }

    private static IllegalArgumentException unexpected(final Lexer.Token token) {
        return new IllegalArgumentException("unexpected '" + token.text() + "' at " + token.position());
    }
}
