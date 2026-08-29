package fr.linesia.addonbridge.runtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.spec.Components;
import org.powernukkitx.block.Block;
import org.powernukkitx.item.ItemTool;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class DiggerRules {

    private final List<Rule> rules;
    private final boolean useEfficiency;
    private final int tier;

    private DiggerRules(List<Rule> rules, boolean useEfficiency, int tier) {
        this.rules = rules;
        this.useEfficiency = useEfficiency;
        this.tier = tier;
    }

    public static DiggerRules parse(JsonObject digger) {
        if (digger == null) {
            return null;
        }
        JsonArray speeds = Json.array(digger, "destroy_speeds");
        if (speeds == null) {
            return null;
        }
        List<Rule> rules = new ArrayList<>();
        int best = 0;
        for (JsonElement element : speeds) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            Integer speed = Json.integer(entry, "speed");
            if (speed == null) {
                speed = 1;
            }
            best = Math.max(best, speed);
            JsonElement block = entry.get("block");
            String name = Components.asString(block);
            String condition = null;
            if (name == null && block != null && block.isJsonObject()) {
                JsonObject target = block.getAsJsonObject();
                name = Json.string(target, "name", null);
                condition = Json.string(target, "tags", null);
            }
            rules.add(new Rule(name, condition, speed));
        }
        if (rules.isEmpty()) {
            return null;
        }
        Boolean efficiency = Json.bool(digger, "use_efficiency");
        return new DiggerRules(rules, efficiency != null && efficiency, tierFor(best));
    }

    private static int tierFor(int speed) {
        if (speed <= 0) {
            return 0;
        }
        if (speed <= 2) {
            return ItemTool.TIER_WOODEN;
        }
        if (speed <= 4) {
            return ItemTool.TIER_STONE;
        }
        if (speed <= 6) {
            return ItemTool.TIER_IRON;
        }
        if (speed <= 8) {
            return ItemTool.TIER_DIAMOND;
        }
        return ItemTool.TIER_NETHERITE;
    }

    public boolean useEfficiency() {
        return useEfficiency;
    }

    public int tier() {
        return tier;
    }

    public Integer speedFor(Block block) {
        if (block == null) {
            return null;
        }
        for (Rule rule : rules) {
            if (rule.name != null && rule.name.equals(block.getId())) {
                return rule.speed;
            }
        }
        for (Rule rule : rules) {
            if (rule.name == null && rule.condition != null && matches(rule.condition, block)) {
                return rule.speed;
            }
        }
        return null;
    }

    static boolean matches(String expression, Block block) {
        return matches(expression, tag -> hasTag(block, tag));
    }

    static boolean matches(String expression, java.util.function.Predicate<String> tags) {
        if (expression == null) {
            return false;
        }
        try {
            Parser parser = new Parser(expression);
            boolean result = parser.or(tags);
            return parser.done() && result;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean hasTag(Block block, String tag) {
        if (block == null || tag.isEmpty()) {
            return false;
        }
        if (block.hasTag(tag)) {
            return true;
        }
        String[] declared = block.getTags();
        return declared != null && Arrays.asList(declared).contains(tag);
    }

    private record Rule(String name, String condition, int speed) {
    }

    private static final class Parser {

        private final String source;
        private int cursor;

        Parser(String source) {
            this.source = source;
        }

        boolean done() {
            skipSpaces();
            return cursor >= source.length();
        }

        boolean or(java.util.function.Predicate<String> tags) {
            boolean value = and(tags);
            while (true) {
                skipSpaces();
                if (consume("||")) {
                    value = and(tags) || value;
                } else {
                    return value;
                }
            }
        }

        private boolean and(java.util.function.Predicate<String> tags) {
            boolean value = unary(tags);
            while (true) {
                skipSpaces();
                if (consume("&&")) {
                    value = unary(tags) && value;
                } else {
                    return value;
                }
            }
        }

        private boolean unary(java.util.function.Predicate<String> tags) {
            skipSpaces();
            if (consume("!")) {
                return !unary(tags);
            }
            return primary(tags);
        }

        private boolean primary(java.util.function.Predicate<String> lookup) {
            skipSpaces();
            if (consume("(")) {
                boolean value = or(lookup);
                skipSpaces();
                consume(")");
                return value;
            }
            String token = readToken();
            String lower = token.toLowerCase(Locale.ROOT);
            if (lower.equals("1") || lower.equals("true")) {
                return true;
            }
            if (lower.equals("0") || lower.equals("false")) {
                return false;
            }
            if (lower.endsWith("any_tag") || lower.endsWith("all_tags")) {
                List<String> tags = readArguments();
                boolean all = lower.endsWith("all_tags");
                boolean matched = all;
                for (String tag : tags) {
                    boolean has = lookup.test(tag);
                    matched = all ? matched && has : matched || has;
                }
                return matched;
            }
            readArguments();
            return false;
        }

        private List<String> readArguments() {
            List<String> arguments = new ArrayList<>();
            skipSpaces();
            if (!consume("(")) {
                return arguments;
            }
            StringBuilder current = new StringBuilder();
            boolean quoted = false;
            while (cursor < source.length()) {
                char c = source.charAt(cursor++);
                if (c == '\'' || c == '"') {
                    if (quoted) {
                        arguments.add(current.toString().trim());
                        current.setLength(0);
                    }
                    quoted = !quoted;
                } else if (c == ')' && !quoted) {
                    break;
                } else if (quoted) {
                    current.append(c);
                }
            }
            return arguments;
        }

        private String readToken() {
            skipSpaces();
            int start = cursor;
            while (cursor < source.length()) {
                char c = source.charAt(cursor);
                if (Character.isLetterOrDigit(c) || c == '.' || c == '_') {
                    cursor++;
                } else {
                    break;
                }
            }
            return source.substring(start, cursor);
        }

        private boolean consume(String text) {
            skipSpaces();
            if (source.startsWith(text, cursor)) {
                cursor += text.length();
                return true;
            }
            return false;
        }

        private void skipSpaces() {
            while (cursor < source.length() && Character.isWhitespace(source.charAt(cursor))) {
                cursor++;
            }
        }
    }
}
