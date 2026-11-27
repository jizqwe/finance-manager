package ru.promoit.finance.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import ru.promoit.finance.core.exception.ValidationException;

public final class CommandLine {

    private final String command;
    private final List<String> positional;
    private final Map<String, String> options;

    private CommandLine(String command, List<String> positional, Map<String, String> options) {
        this.command = command;
        this.positional = positional;
        this.options = options;
    }

    public static CommandLine parse(String line) {
        List<String> tokens = tokenize(line);
        if (tokens.isEmpty()) {
            return new CommandLine("", List.of(), Map.of());
        }
        List<String> positional = new ArrayList<>();
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 1; i < tokens.size(); i++) {
            String token = tokens.get(i);
            if (token.startsWith("--") && token.length() > 2) {
                String key = token.substring(2).toLowerCase(Locale.ROOT);
                if (i + 1 >= tokens.size()) {
                    throw new ValidationException("Для параметра " + token + " не указано значение.");
                }
                options.put(key, tokens.get(++i));
            } else {
                positional.add(token);
            }
        }
        return new CommandLine(tokens.get(0).toLowerCase(Locale.ROOT), Collections.unmodifiableList(positional),
                Collections.unmodifiableMap(options));
    }

    public static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        boolean hasToken = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '﻿') {
                continue;
            }
            if (c == '"') {
                quoted = !quoted;
                hasToken = true;
            } else if (Character.isWhitespace(c) && !quoted) {
                if (hasToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
            } else {
                current.append(c);
                hasToken = true;
            }
        }
        if (quoted) {
            throw new ValidationException("Незакрытая кавычка в команде.");
        }
        if (hasToken) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    public String command() {
        return command;
    }

    public List<String> positional() {
        return positional;
    }

    public String arg(int index, String usage) {
        if (index >= positional.size()) {
            throw new ValidationException("Не хватает аргументов. Использование: " + usage);
        }
        return positional.get(index);
    }

    public String rest(int fromIndex) {
        if (fromIndex >= positional.size()) {
            return "";
        }
        return String.join(" ", positional.subList(fromIndex, positional.size()));
    }

    public Optional<String> option(String name) {
        return Optional.ofNullable(options.get(name));
    }

    public void requireOptions(Set<String> allowed) {
        for (String key : options.keySet()) {
            if (!allowed.contains(key)) {
                throw new ValidationException("Неизвестный параметр --" + key + ". Допустимо: "
                        + (allowed.isEmpty() ? "нет параметров" : "--" + String.join(", --", allowed)));
            }
        }
    }

    public void requireMaxArgs(int max, String usage) {
        if (positional.size() > max) {
            throw new ValidationException("Лишние аргументы. Использование: " + usage
                    + ". Названия с пробелами берите в кавычки.");
        }
    }
}
