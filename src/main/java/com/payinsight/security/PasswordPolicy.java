package com.payinsight.security;

import java.util.ArrayList;
import java.util.List;

/** Minimal password rules applied when an account is created or a password is changed. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;

    private PasswordPolicy() {
    }

    public static List<String> check(String username, char[] password) {
        List<String> problems = new ArrayList<>();
        String p = new String(password);
        if (p.length() < MIN_LENGTH) {
            problems.add("The password must have at least " + MIN_LENGTH + " characters.");
        }
        if (username != null && !username.isBlank() && p.toLowerCase().contains(username.toLowerCase())) {
            problems.add("The password must not contain the username.");
        }
        if (p.chars().distinct().count() < 5) {
            problems.add("The password is too repetitive.");
        }
        if (p.chars().noneMatch(Character::isDigit) || p.chars().noneMatch(Character::isLetter)) {
            problems.add("The password must contain letters and digits.");
        }
        return problems;
    }
}
