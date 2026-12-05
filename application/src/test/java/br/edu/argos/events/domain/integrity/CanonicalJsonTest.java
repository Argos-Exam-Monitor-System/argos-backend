package br.edu.argos.events.domain.integrity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

/** JSON canônico do campo {@code data} (RFC 8785), com os exemplos da própria RFC (SPEC-012). */
class CanonicalJsonTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Test
  void serializesTheMainExampleOfTheRfc() {
    // RFC 8785, seção 3.2.4.
    var input =
        """
        {
          "numbers": [333333333.33333329, 1E30, 4.50, 2e-3, 0.000000000000000000000000001],
          "string": "\\u20ac$\\u000F\\u000aA'\\u0042\\u0022\\u005c\\\\\\"\\/",
          "literals": [null, true, false]
        }
        """;

    assertThat(CanonicalJson.serialize(parse(input)))
        .isEqualTo(
            "{\"literals\":[null,true,false],"
                + "\"numbers\":[333333333.3333333,1e+30,4.5,0.002,1e-27],"
                + "\"string\":\"€$\\u000f\\nA'B\\\"\\\\\\\\\\\"/\"}");
  }

  @Test
  void sortsKeysByUtf16CodeUnits() {
    // RFC 8785, seção 3.2.3.
    var input =
        """
        {
          "\\u20ac": "Euro Sign",
          "\\r": "Carriage Return",
          "\\ufb33": "Hebrew Letter Dalet With Dagesh",
          "1": "One",
          "\\ud83d\\ude00": "Emoji: Grinning Face",
          "\\u0080": "Control",
          "\\u00f6": "Latin Small Letter O With Diaeresis"
        }
        """;

    var canonical = CanonicalJson.serialize(parse(input));

    assertThat(
            Arrays.stream(canonical.split("\"[^\"]*\":\""))
                .skip(1)
                .map(value -> value.substring(0, value.indexOf('"')))
                .toList())
        .containsExactly(
            "Carriage Return",
            "One",
            "Control",
            "Latin Small Letter O With Diaeresis",
            "Euro Sign",
            "Emoji: Grinning Face",
            "Hebrew Letter Dalet With Dagesh");
  }

  @Test
  void ordersUppercaseBeforeLowercaseAndNestedObjectsToo() {
    var nested = new LinkedHashMap<String, Object>();
    nested.put("b", 2);
    nested.put("a", 1);
    var data = new LinkedHashMap<String, Object>();
    data.put("alpha", nested);
    data.put("Zeta", List.of(nested));

    assertThat(CanonicalJson.serialize(data))
        .isEqualTo("{\"Zeta\":[{\"a\":1,\"b\":2}],\"alpha\":{\"a\":1,\"b\":2}}");
  }

  @Test
  void escapesOnlyWhatTheRfcRequires() {
    var data = new HashMap<String, Object>();
    data.put("title", "Prova — Avaliação \"final\"\t📝\b\f\r\n\u0001\u001f\u007f\\/");

    assertThat(CanonicalJson.serialize(data))
        .isEqualTo(
            "{\"title\":\"Prova — Avaliação \\\"final\\\"\\t📝\\b\\f\\r\\n\\u0001\\u001f\u007f\\\\/\"}");
  }

  @ParameterizedTest(name = "{0} -> {1}")
  @CsvSource({
    // RFC 8785, apêndice B.
    "0000000000000000, 0",
    "8000000000000000, 0",
    "0000000000000001, 5e-324",
    "8000000000000001, -5e-324",
    "7fefffffffffffff, 1.7976931348623157e+308",
    "ffefffffffffffff, -1.7976931348623157e+308",
    "4340000000000000, 9007199254740992",
    "c340000000000000, -9007199254740992",
    "4430000000000000, 295147905179352830000",
    "44b52d02c7e14af5, 9.999999999999997e+22",
    "44b52d02c7e14af6, 1e+23",
    "44b52d02c7e14af7, 1.0000000000000001e+23",
    "444b1ae4d6e2ef4e, 999999999999999700000",
    "444b1ae4d6e2ef4f, 999999999999999900000",
    "444b1ae4d6e2ef50, 1e+21",
    "3eb0c6f7a0b5ed8c, 9.999999999999997e-7",
    "3eb0c6f7a0b5ed8d, 0.000001",
    "41b3de4355555553, 333333333.3333332",
    "41b3de4355555554, 333333333.33333325",
    "41b3de4355555555, 333333333.3333333",
    "41b3de4355555556, 333333333.3333334",
    "41b3de4355555557, 333333333.33333343",
    "becbf647612f3696, -0.0000033333333333333333",
    "43143ff3c1cb0959, 1424953923781206.2"
  })
  void writesNumbersLikeEcmaScript(String ieee754, String expected) {
    var value = Double.longBitsToDouble(Long.parseUnsignedLong(ieee754, 16));

    assertThat(CanonicalJson.serialize(List.of(value))).isEqualTo("[" + expected + "]");
  }

  @Test
  void treatsEveryJavaNumberAsAnIeee754Double() {
    assertThat(
            CanonicalJson.serialize(
                List.of(
                    1.0,
                    0.5,
                    42,
                    42L,
                    (short) 7,
                    1.5f,
                    new BigDecimal("4.50"),
                    new BigInteger("100000000000000000000000"),
                    9007199254740993L)))
        .isEqualTo("[1,0.5,42,42,7,1.5,4.5,1e+23,9007199254740992]");
  }

  @Test
  void writesLiteralsAndEmptyContainers() {
    var data = new HashMap<String, Object>();
    data.put("empty_object", Map.of());
    data.put("empty_list", List.of());
    data.put("flag", false);
    data.put("nothing", null);

    assertThat(CanonicalJson.serialize(data))
        .isEqualTo("{\"empty_list\":[],\"empty_object\":{},\"flag\":false,\"nothing\":null}");
    assertThat(CanonicalJson.serialize(Map.of())).isEqualTo("{}");
  }

  @Test
  void refusesValuesOutsideJson() {
    assertThatThrownBy(() -> CanonicalJson.serialize(List.of(Double.NaN)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CanonicalJson.serialize(List.of(Double.POSITIVE_INFINITY)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CanonicalJson.serialize(List.of(new BigDecimal("1e400"))))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CanonicalJson.serialize(List.of(new Object())))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CanonicalJson.serialize(Map.of(1, "chave não textual")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CanonicalJson.serialize(List.of("\ud800 sem par")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static Object parse(String json) {
    return JSON.readValue(json, Object.class);
  }
}
