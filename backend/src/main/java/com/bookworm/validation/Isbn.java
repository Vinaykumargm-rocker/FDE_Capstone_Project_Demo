package com.bookworm.validation;

/** ISBN-10 and ISBN-13 checksum validation. Hyphens and spaces are ignored. */
public final class Isbn {

    private Isbn() {
    }

    /** Removes hyphens and spaces and upper-cases the check character. */
    public static String normalize(String raw) {
        return raw.replaceAll("[\\s-]", "").toUpperCase();
    }

    /** True when the (normalised) value is a valid ISBN-10 or ISBN-13. */
    public static boolean isValid(String isbn) {
        if (isbn.matches("\\d{13}")) {
            int sum = 0;
            for (int i = 0; i < 12; i++) {
                sum += (isbn.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            }
            return (10 - sum % 10) % 10 == isbn.charAt(12) - '0';
        }
        if (isbn.matches("\\d{9}[\\dX]")) {
            int sum = 0;
            for (int i = 0; i < 9; i++) {
                sum += (isbn.charAt(i) - '0') * (10 - i);
            }
            sum += isbn.charAt(9) == 'X' ? 10 : isbn.charAt(9) - '0';
            return sum % 11 == 0;
        }
        return false;
    }
}
