package noleto.vinicius.a.everything.store.api.modules.user;

/** CPF: 11 dígitos, não todos iguais, com os dois dígitos verificadores certos. */
public final class Cpf {

    private Cpf() {
    }

    public static boolean isValid(String digits) {
        if (digits == null || !digits.matches("\\d{11}") || digits.chars().distinct().count() == 1) {
            return false;
        }

        return checkDigit(digits, 9) == digits.charAt(9) - '0' && checkDigit(digits, 10) == digits.charAt(10) - '0';
    }

    private static int checkDigit(String digits, int length) {
        int sum = 0;

        for (int index = 0; index < length; index++) {
            sum += (digits.charAt(index) - '0') * (length + 1 - index);
        }

        int rest = (sum * 10) % 11;
        return rest == 10 ? 0 : rest;
    }
}
