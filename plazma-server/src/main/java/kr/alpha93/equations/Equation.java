package kr.alpha93.equations;

import java.util.HashMap;
import java.util.Map;

/**
 * An immutable arithmetic expression compiled from a string.
 * Values are bound positionally, in the order the variable names were declared in {@link #compile}.
 */
@FunctionalInterface
public interface Equation {

    double applyAsDouble(final double... values);

    /**
     * @throws IllegalArgumentException if the source is malformed, references an undeclared variable,
     *                                  or the declared variables contain duplicates
     */
    static Equation compile(final String source, final String... variables) {
        final Map<String, Integer> slots = HashMap.newHashMap(variables.length);
        for (int slot = 0; slot < variables.length; slot++) {
            if (slots.putIfAbsent(variables[slot], slot) != null) {
                throw new IllegalArgumentException("duplicate variable: " + variables[slot]);
            }
        }
        final Node root = Parser.parse(source, slots);
        final int arity = variables.length;
        return (final double[] values) -> {
            if (values.length != arity) {
                throw new IllegalArgumentException("expected " + arity + " values but got " + values.length);
            }
            return root.eval(values);
        };
    }
}
