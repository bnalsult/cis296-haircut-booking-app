package model;

import java.util.regex.Pattern;

/** Email address validation. Deliberately simple: one @, a dotted domain, no spaces or line breaks. */
public final class Emails {
    private static final Pattern SIMPLE = Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");

    private Emails() {
    }

    public static boolean isValid(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        return trimmed.length() <= 254 && SIMPLE.matcher(trimmed).matches();
    }
}
