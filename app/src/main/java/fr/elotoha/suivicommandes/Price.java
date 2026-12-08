package fr.elotoha.suivicommandes;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Pattern;

final class Price {
    private static final Pattern AMOUNT =
            Pattern.compile("(?:[0-9]+|[0-9]{1,3}(?: [0-9]{3})+)(?:[,.][0-9]{0,2})?|[,.][0-9]{1,2}");

    private Price() {}

    static Long parse(String input) {
        String amount = input.replace('\u00a0', ' ').replace('\u202f', ' ').trim();
        if (amount.isEmpty()) return null;
        if (!AMOUNT.matcher(amount).matches()) throw new IllegalArgumentException("Invalid amount");
        return new BigDecimal(amount.replace(" ", "").replace(',', '.')).movePointRight(2).longValueExact();
    }

    static String display(long cents) {
        return NumberFormat.getCurrencyInstance(Locale.FRANCE).format(BigDecimal.valueOf(cents, 2));
    }

    static String forInput(long cents) {
        return BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',');
    }
}
