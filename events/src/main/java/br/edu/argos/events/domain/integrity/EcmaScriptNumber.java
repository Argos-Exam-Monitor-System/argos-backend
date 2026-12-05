package br.edu.argos.events.domain.integrity;

import java.math.BigDecimal;

/**
 * Escrita de um {@code double} pela regra do {@code Number.prototype.toString} do ECMAScript
 * (ECMA-262, 7.1.12.1), exigida pela RFC 8785, seção 3.2.2.3.
 *
 * <p>Os dígitos vêm do {@link Double#toString(double)}, que desde o Java 19 devolve o decimal mais
 * curto que volta ao mesmo {@code double}. A diferença é que o Java escreve pelo menos dois
 * dígitos: quando há um decimal de um dígito que também volta ao mesmo valor, o ECMAScript usa esse
 * (por exemplo, {@code 5e-324}, que o Java escreve {@code 4.9E-324}).
 */
final class EcmaScriptNumber {

  private EcmaScriptNumber() {}

  static String format(double value) {
    if (value == 0) {
      return "0";
    }
    if (value < 0) {
      return "-" + format(-value);
    }
    var shortest = shortestDecimal(value);
    var digits = shortest.unscaledValue().toString();
    var length = digits.length();
    // value = 0.digits × 10^exponent, o "n" do ECMA-262.
    var exponent = length - shortest.scale();

    if (length <= exponent && exponent <= 21) {
      return digits + "0".repeat(exponent - length);
    }
    if (0 < exponent && exponent <= 21) {
      return digits.substring(0, exponent) + "." + digits.substring(exponent);
    }
    if (-6 < exponent && exponent <= 0) {
      return "0." + "0".repeat(-exponent) + digits;
    }
    var power = exponent - 1;
    var mantissa = length == 1 ? digits : digits.charAt(0) + "." + digits.substring(1);
    return mantissa + "e" + (power < 0 ? "-" : "+") + Math.abs(power);
  }

  private static BigDecimal shortestDecimal(double value) {
    var decimal = new BigDecimal(Double.toString(value)).stripTrailingZeros();
    var digits = decimal.unscaledValue().toString();
    if (digits.length() != 2) {
      return decimal;
    }
    var exponent = digits.length() - decimal.scale();
    var first = digits.charAt(0) - '0';
    var exact = new BigDecimal(value);
    BigDecimal best = null;
    for (var candidateDigit : new int[] {first, first + 1}) {
      var candidate = BigDecimal.valueOf(candidateDigit).scaleByPowerOfTen(exponent - 1);
      // A forma canônica exige o mesmo double exato, sem tolerância de arredondamento.
      if (Double.compare(Double.parseDouble(candidate.toString()), value) != 0) {
        continue;
      }
      if (best == null || isCloser(candidate, best, exact)) {
        best = candidate;
      }
    }
    return best == null ? decimal : best.stripTrailingZeros();
  }

  /** Mais próximo do valor exato; no empate, o dígito par (ECMA-262, 7.1.12.1, passo 5). */
  private static boolean isCloser(BigDecimal candidate, BigDecimal best, BigDecimal exact) {
    var comparison = candidate.subtract(exact).abs().compareTo(best.subtract(exact).abs());
    if (comparison != 0) {
      return comparison < 0;
    }
    return !candidate.unscaledValue().testBit(0);
  }
}
