package dev.buildpali.core.logic.expression;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Translates FAWE comparison expressions into native function calls while preserving operand boundaries. */
public final class WorldEditExpressions {
    private WorldEditExpressions() {}

    // Quoted mask arguments are opaque. Relational comparisons bind inside equality operands.
    private static final Pattern TOKEN = Pattern.compile(
            "'(?:\\\\.|[^'\\\\])*'|\"(?:\\\\.|[^\"\\\\])*\"|~=|==|!=|<=|>=|[-+*/^%]=|&&|\\|\\||[(),;=?:^]");

    public static String convert(String input) {
        if (!input.contains("~=") && input.indexOf('^') < 0) return input;
        Deque<Group> outer = new ArrayDeque<>();
        Group group = new Group();
        Matcher tokens = TOKEN.matcher(input);
        int end = 0;
        while (tokens.find()) {
            group.operand.append(input, end, tokens.start());
            end = tokens.end();
            String token = tokens.group();
            switch (token) {
                case "(":
                    outer.push(group);
                    group = new Group();
                    break;
                case ")":
                    if (outer.isEmpty()) return input;
                    String inner = group.finish();
                    group = outer.pop();
                    group.operand.append('(').append(inner).append(')');
                    break;
                case "~=": case "==": case "!=":
                    group.fold();
                    group.operator = token;
                    break;
                case "^":
                    group.operand.append("**");
                    break;
                case ",": case ";": case "=": case "+=": case "-=": case "*=": case "/=":
                case "&&": case "||": case "?": case ":":
                    group.separate(token);
                    break;
                default:
                    group.operand.append(token);
            }
        }
        group.operand.append(input, end, input.length());
        return outer.isEmpty() ? group.finish() : input;
    }

    private static final class Group {
        final StringBuilder output = new StringBuilder();
        final StringBuilder operand = new StringBuilder();
        String left;
        String operator;

        void fold() {
            String right = operand.toString();
            operand.setLength(0);
            if (operator == null) {
                left = right;
            } else if ("~=".equals(operator)) {
                left = "approx(" + left.trim() + "," + right.trim() + ")";
            } else {
                left = "(" + left + ")" + operator + "(" + right + ")";
            }
        }

        void separate(String token) {
            fold();
            output.append(left).append(token);
            left = null;
            operator = null;
        }

        String finish() {
            separate("");
            return output.toString();
        }
    }
}
