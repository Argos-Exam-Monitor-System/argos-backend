package br.edu.argos.sessions.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * Código de ingresso (RF-12; PT-PD-18; SPEC-011, seção 7.3). O banco guarda só o SHA-256 do código
 * normalizado; o texto aparece apenas nas respostas de criação e de troca (API-Q-12).
 */
public final class AccessCode {

  /** Sem {@code 0}, {@code O}, {@code 1}, {@code I} e {@code L}, que se confundem na leitura. */
  public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

  public static final int LENGTH = 6;

  private AccessCode() {}

  /** Código novo, já normalizado. */
  public static String generate(RandomGenerator random) {
    var code = new StringBuilder(LENGTH);
    for (var index = 0; index < LENGTH; index++) {
      code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
    }
    return code.toString();
  }

  /** Maiúsculas e sem espaços em branco (PT-PD-18). */
  public static String normalize(String code) {
    return code.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
  }

  /** SHA-256 em hexadecimal minúsculo do código normalizado. */
  public static String hash(String code) {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of()
          .formatHex(digest.digest(normalize(code).getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 indisponível.", exception);
    }
  }
}
