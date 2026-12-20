// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/game24/Game24Rules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import net.minecraft.util.RandomSource;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;

public final class Game24Rules {

    public static final int NUMBER_COUNT = 4;
    public static final int VALUE_MIN = 1;
    public static final int TARGET = 24;
    public static final int MAX_TOKENS = NUMBER_COUNT * 2 - 1 + 6;

    public enum DrawRange {

        ONE_TO_TEN(10, 10),
        ONE_TO_THIRTEEN(13, 15);

        public static final DrawRange[] ALL = values();

        private final int max;
        private final long runReward;

        DrawRange(int max, long runReward) {
            this.max = max;
            this.runReward = runReward;
        }

        public int min() {
            return VALUE_MIN;
        }

        public int max() {
            return max;
        }

        public long runReward() {
            return runReward;
        }

        public static @Nullable DrawRange of(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null;
        }
    }

    public static final int ADD = NUMBER_COUNT;
    public static final int SUB = NUMBER_COUNT + 1;
    public static final int MUL = NUMBER_COUNT + 2;
    public static final int DIV = NUMBER_COUNT + 3;
    public static final int LEFT = NUMBER_COUNT + 4;
    public static final int RIGHT = NUMBER_COUNT + 5;
    public static final int TOKEN_COUNT = NUMBER_COUNT + 6;

    private static final String[] TOKEN_TEXT = { "+", "−", "×", "÷", "(", ")" };

    private Game24Rules() {}

    public static Game24Rules create() {
        return new Game24Rules();
    }

    public static boolean isToken(int token) {
        return token >= 0 && token < TOKEN_COUNT;
    }

    public static boolean isNumberToken(int token) {
        return token >= 0 && token < NUMBER_COUNT;
    }

    public static boolean isOperator(int token) {
        return token >= ADD && token <= DIV;
    }

    public static @Nullable String tokenText(int token) {
        return isToken(token) && !isNumberToken(token) ? TOKEN_TEXT[token - ADD] : null;
    }

    public int[] deal(RandomSource random, DrawRange range) {
        int[] numbers = new int[NUMBER_COUNT];
        int span = range.max() - range.min() + 1;
        do {
            for (int index = 0; index < NUMBER_COUNT; index++) {
                numbers[index] = range.min() + random.nextInt(span);
            }
        } while (hint(numbers).isEmpty());
        return numbers;
    }

    public static boolean isValidSyntax(int[] tokens) {
        if (tokens.length == 0 || tokens.length > MAX_TOKENS) return false;
        boolean expectOperand = true;
        int depth = 0;
        for (int token : tokens) {
            if (isNumberToken(token)) {
                if (!expectOperand) return false;
                expectOperand = false;
            } else if (token == LEFT) {
                if (!expectOperand) return false;
                depth++;
            } else if (token == RIGHT) {
                if (expectOperand || depth == 0) return false;
                depth--;
            } else if (isOperator(token)) {
                if (expectOperand) return false;
                expectOperand = true;
            } else {
                return false;
            }
        }
        return depth == 0 && !expectOperand;
    }

    public boolean isSolution(int[] tokens, int[] numbers) {
        if (numbers.length != NUMBER_COUNT || !isValidSyntax(tokens)) return false;
        int used = 0;
        for (int token : tokens) {
            if (!isNumberToken(token)) continue;
            if ((used & (1 << token)) != 0) return false;
            used |= 1 << token;
        }
        if (used != (1 << NUMBER_COUNT) - 1) return false;
        Frac value = evaluate(tokens, numbers);
        return value != null && value.isTarget();
    }

    public String hint(int[] numbers) {
        if (numbers.length != NUMBER_COUNT) return "";
        Frac[] values = new Frac[NUMBER_COUNT];
        String[] texts = new String[NUMBER_COUNT];
        for (int index = 0; index < NUMBER_COUNT; index++) {
            values[index] = Frac.ofValue(numbers[index]);
            texts[index] = Integer.toString(numbers[index]);
        }
        return solve(values, texts, NUMBER_COUNT);
    }

    private static String solve(Frac[] values, String[] texts, int count) {
        if (count == 1) return values[0].isTarget() ? texts[0] : "";
        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                Frac left = values[i];
                Frac right = values[j];
                String leftText = texts[i];
                String rightText = texts[j];
                values[j] = values[count - 1];
                texts[j] = texts[count - 1];
                String found = "";
                for (int combination = 0; combination < 6 && found.isEmpty(); combination++) {
                    Frac value = combine(left, right, combination);
                    if (value == null) continue;
                    values[i] = value;
                    texts[i] = combineText(leftText, rightText, combination);
                    found = solve(values, texts, count - 1);
                }
                values[i] = left;
                texts[i] = leftText;
                values[j] = right;
                texts[j] = rightText;
                if (!found.isEmpty()) return found;
            }
        }
        return "";
    }

    private static @Nullable Frac combine(Frac left, Frac right, int combination) {
        return switch (combination) {
            case 0 -> left.add(right);
            case 1 -> left.sub(right);
            case 2 -> right.sub(left);
            case 3 -> left.mul(right);
            case 4 -> left.div(right);
            default -> right.div(left);
        };
    }

    private static String combineText(String leftText, String rightText, int combination) {
        return switch (combination) {
            case 0 -> "(" + leftText + " + " + rightText + ")";
            case 1 -> "(" + leftText + " − " + rightText + ")";
            case 2 -> "(" + rightText + " − " + leftText + ")";
            case 3 -> leftText + " × " + rightText;
            case 4 -> leftText + " ÷ " + asDivisor(rightText);
            default -> rightText + " ÷ " + asDivisor(leftText);
        };
    }

    private static String asDivisor(String text) {
        int depth = 0;
        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (current == '(') {
                depth++;
            } else if (current == ')') {
                depth--;
            } else if (depth == 0 && (current == '×' || current == '÷')) {
                return "(" + text + ")";
            }
        }
        return text;
    }

    private static @Nullable Frac evaluate(int[] tokens, int[] numbers) {
        ArrayDeque<Frac> values = new ArrayDeque<>(tokens.length);
        IntArrayList operators = new IntArrayList(tokens.length);
        for (int token : tokens) {
            if (isNumberToken(token)) {
                values.push(Frac.ofValue(numbers[token]));
            } else if (token == LEFT) {
                operators.add(token);
            } else if (token == RIGHT) {
                while (!operators.isEmpty() && operators.getInt(operators.size() - 1) != LEFT) {
                    Frac value = apply(operators.removeInt(operators.size() - 1), values);
                    if (value == null) return null;
                    values.push(value);
                }
                if (operators.isEmpty()) return null;
                operators.removeInt(operators.size() - 1);
            } else {
                while (!operators.isEmpty() && precedence(operators.getInt(operators.size() - 1)) >= precedence(token)) {
                    Frac value = apply(operators.removeInt(operators.size() - 1), values);
                    if (value == null) return null;
                    values.push(value);
                }
                operators.add(token);
            }
        }
        while (!operators.isEmpty()) {
            Frac value = apply(operators.removeInt(operators.size() - 1), values);
            if (value == null) return null;
            values.push(value);
        }
        return values.size() == 1 ? values.pop() : null;
    }

    private static @Nullable Frac apply(int operator, ArrayDeque<Frac> values) {
        if (values.size() < 2) return null;
        Frac right = values.pop();
        Frac left = values.pop();
        return switch (operator) {
            case ADD -> left.add(right);
            case SUB -> left.sub(right);
            case MUL -> left.mul(right);
            case DIV -> left.div(right);
            default -> null;
        };
    }

    private static int precedence(int operator) {
        if (operator == MUL || operator == DIV) return 2;
        return operator == LEFT ? 0 : 1;
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long next = a % b;
            a = b;
            b = next;
        }
        return a;
    }

    private record Frac(long num, long den) {

        static Frac ofValue(long value) {
            return new Frac(value, 1);
        }

        static @Nullable Frac of(long num, long den) {
            if (den == 0) return null;
            if (den < 0) {
                num = -num;
                den = -den;
            }
            long divisor = gcd(Math.abs(num), den);
            return new Frac(num / divisor, den / divisor);
        }

        boolean isTarget() {
            return num == (long) TARGET * den;
        }

        Frac add(Frac other) {
            return of(num * other.den + other.num * den, den * other.den);
        }

        Frac sub(Frac other) {
            return of(num * other.den - other.num * den, den * other.den);
        }

        Frac mul(Frac other) {
            return of(num * other.num, den * other.den);
        }

        @Nullable
        Frac div(Frac other) {
            return other.num == 0 ? null : of(num * other.den, den * other.num);
        }
    }
}
