package com.example.furikomi.common;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * messages.properties（UTF-8）からメッセージ本文を組み立てる。
 */
public final class Messages {

    private static final String BUNDLE = "messages";

    private Messages() {
    }

    public static String format(MessageId id, Object... args) {
        return format(id.code(), args);
    }

    public static String format(String key, Object... args) {
        String pattern;
        try {
            pattern = ResourceBundle.getBundle(BUNDLE, Locale.JAPANESE, Messages.class.getClassLoader()).getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        if (args == null || args.length == 0) {
            return pattern;
        }
        return new MessageFormat(pattern, Locale.JAPANESE).format(args);
    }
}
