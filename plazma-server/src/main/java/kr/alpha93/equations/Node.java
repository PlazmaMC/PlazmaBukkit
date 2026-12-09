package kr.alpha93.equations;

sealed interface Node {

    double eval(final double[] variables);

    record Constant(double value) implements Node {

        @Override
        public double eval(final double[] variables) {
            return value;
        }
    }

    record Variable(int slot) implements Node {

        @Override
        public double eval(final double[] variables) {
            return variables[slot];
        }
    }

    record Negate(Node operand) implements Node {

        @Override
        public double eval(final double[] variables) {
            return -operand.eval(variables);
        }
    }

    record Add(Node left, Node right) implements Node {

        @Override
        public double eval(final double[] variables) {
            return left.eval(variables) + right.eval(variables);
        }
    }

    record Subtract(Node left, Node right) implements Node {

        @Override
        public double eval(final double[] variables) {
            return left.eval(variables) - right.eval(variables);
        }
    }

    record Multiply(Node left, Node right) implements Node {

        @Override
        public double eval(final double[] variables) {
            return left.eval(variables) * right.eval(variables);
        }
    }

    record Divide(Node left, Node right) implements Node {

        @Override
        public double eval(final double[] variables) {
            return left.eval(variables) / right.eval(variables);
        }
    }

    record Remainder(Node left, Node right) implements Node {

        @Override
        public double eval(final double[] variables) {
            return left.eval(variables) % right.eval(variables);
        }
    }

    record Power(Node left, Node right) implements Node {

        @Override
        public double eval(final double[] variables) {
            return Math.pow(left.eval(variables), right.eval(variables));
        }
    }
}
