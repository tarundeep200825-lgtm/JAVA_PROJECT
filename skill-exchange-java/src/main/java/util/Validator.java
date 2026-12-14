package util;

import java.util.regex.Pattern;

/** Input checks using regular expressions. */
public class Validator {
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9_]{3,20}$");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z][A-Za-z .'-]{1,39}$");

    public static boolean isValidEmail(String s) { return s != null && EMAIL.matcher(s).matches(); }

    public static boolean isValidUsername(String s) { return s != null && USERNAME.matcher(s).matches(); }

    public static boolean isValidName(String s) { return s != null && NAME.matcher(s).matches(); }

    public static boolean isValidPassword(String s) { return s != null && s.length() >= 6; }

    public static boolean isValidRating(int r) { return r >= 1 && r <= 5; }
}
