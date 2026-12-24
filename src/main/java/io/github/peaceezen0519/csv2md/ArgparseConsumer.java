package io.github.peaceezen0519.csv2md;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;
import java.util.regex.Pattern;
import picocli.CommandLine.IParameterConsumer;
import picocli.CommandLine.Model.ArgSpec;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParameterException;

/**
 * Decides which arguments belong to an option by the rules of Python's argparse, which differ from
 * picocli's:
 *
 * <ul>
 *   <li>{@code -c -1} passes the value -1, although it looks like an option.
 *   <li>{@code -c 0 1} passes two values, but {@code --center-aligned-columns=0 1} passes one.
 *   <li>If an option is repeated, the last one replaces the others.
 * </ul>
 */
abstract sealed class ArgparseConsumer implements IParameterConsumer {
    private static final Pattern NEGATIVE_NUMBER =
            Pattern.compile("-(\\p{Nd}+(_\\p{Nd}+)*(\\.\\p{Nd}+(_\\p{Nd}+)*)?|\\.\\p{Nd}+(_\\p{Nd}+)*)");

    /** For options that take exactly one value. */
    static final class OneString extends ArgparseConsumer {
        @Override
        public void consumeParameters(Stack<String> args, ArgSpec option, CommandSpec command) {
            option.setValue(popOne(args, option, command));
        }
    }

    /** For options that take exactly one whole number, which must be at least 1. */
    static final class PositiveInteger extends ArgparseConsumer {
        @Override
        public void consumeParameters(Stack<String> args, ArgSpec option, CommandSpec command) {
            int value = parse(popOne(args, option, command), option, command);
            if (value < 1) {
                throw error(command, option, "must be at least 1");
            }
            option.setValue(value);
        }
    }

    /** For options that take any number of whole numbers. */
    static final class Integers extends ArgparseConsumer {
        @Override
        public void consumeParameters(Stack<String> args, ArgSpec option, CommandSpec command) {
            List<Integer> values = new ArrayList<>();
            if (isAttached(args, command)) {
                values.add(parse(args.pop(), option, command));
            } else {
                while (!args.isEmpty() && !isOption(args.peek())) {
                    values.add(parse(args.pop(), option, command));
                }
            }
            option.setValue(values);
        }
    }

    private static String popOne(Stack<String> args, ArgSpec option, CommandSpec command) {
        if (!isAttached(args, command) && (args.isEmpty() || isOption(args.peek()))) {
            throw error(command, option, "expected one argument");
        }
        return args.pop();
    }

    private static int parse(String value, ArgSpec option, CommandSpec command) {
        try {
            return PythonInt.parse(value);
        } catch (NumberFormatException e) {
            throw error(command, option, "invalid int value: '" + value + "'");
        }
    }

    /**
     * Whether the next value was written in one piece with the option, as in {@code -c0}. In that
     * case picocli has split the original argument, so the value is not among the originals.
     */
    private static boolean isAttached(Stack<String> args, CommandSpec command) {
        String[] original = ((Csv2md) command.userObject()).arguments();
        return !args.isEmpty() && !original[original.length - args.size()].equals(args.peek());
    }

    private static boolean isOption(String arg) {
        return arg.length() > 1
                && arg.startsWith("-")
                && !arg.contains(" ")
                && !NEGATIVE_NUMBER.matcher(arg).matches();
    }

    private static ParameterException error(CommandSpec command, ArgSpec option, String message) {
        String names = String.join("/", ((OptionSpec) option).names());
        return new ParameterException(
                command.commandLine(), "argument " + names + ": " + message);
    }
}
