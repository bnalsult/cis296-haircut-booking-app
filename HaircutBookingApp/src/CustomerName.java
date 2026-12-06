package model;

/**
 * Turns a typed-in customer name into the key used to recognise the same person.
 * Spaces around the name are ignored and ASCII letters are case-insensitive, exactly like the
 * LOWER(TRIM(...)) comparisons in the SQL, so "Alice" and " alice " are one customer everywhere.
 */
public final class CustomerName {
    private CustomerName() {
    }

    public static String key(String name) {
        if (name == null) {
            return "";
        }
        int start = 0;
        int end = name.length();
        while (start < end && name.charAt(start) == ' ') {
            start++;
        }
        while (end > start && name.charAt(end - 1) == ' ') {
            end--;
        }
        StringBuilder key = new StringBuilder(end - start);
        for (int i = start; i < end; i++) {
            char c = name.charAt(i);
            key.append(c >= 'A' && c <= 'Z' ? (char) (c + 32) : c);
        }
        return key.toString();
    }
}
