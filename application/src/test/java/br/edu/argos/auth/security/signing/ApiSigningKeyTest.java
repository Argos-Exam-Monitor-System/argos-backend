package br.edu.argos.auth.security.signing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.auth.api.ProofTokenRequest;
import br.edu.argos.support.TestSigningKeys;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Chave ES256 da API, assinatura destacada e token da prova (SPEC-014, seções 7.4 e 7.5, Q-09 e
 * Q-11). As chaves são geradas no teste; nenhuma fica versionada.
 */
class ApiSigningKeyTest {

  @Test
  void readsTheOpensslPemAndSignsWithIt() throws Exception {
    var pair = generate("secp256r1");
    var key = ApiSigningKey.parse(opensslPem(pair));

    assertThat(key.publicKey().getW()).isEqualTo(((ECPublicKey) pair.getPublic()).getW());
    var expectedKid =
        new ECKey.Builder(Curve.P_256, (ECPublicKey) pair.getPublic())
            .build()
            .computeThumbprint()
            .toString();
    assertThat(key.kid()).isEqualTo(expectedKid);
    var jwk = key.publicJwk();
    assertThat(jwk.isPrivate()).isFalse();
    assertThat(jwk.getAlgorithm()).isEqualTo(JWSAlgorithm.ES256);

    var signer = new ApiSignatures(key);
    var content = "{\"items\":[],\"version\":1}".getBytes(StandardCharsets.UTF_8);
    var signature = signer.sign(content);
    assertThat(signature.kid()).isEqualTo(key.kid());
    assertThat(Base64.getUrlDecoder().decode(signature.value())).hasSize(64);
    assertThat(signer.verify(content, signature.value())).isTrue();
    assertThat(signer.verify("outro".getBytes(StandardCharsets.UTF_8), signature.value()))
        .isFalse();
    assertThat(signer.verify(content, "")).isFalse();
    assertThat(signer.verify(content, null)).isFalse();
    assertThat(signer.verify(content, "%%%")).isFalse();
    var otherKey = new ApiSignatures(ApiSigningKey.generate());
    assertThat(otherKey.verify(content, signature.value())).isFalse();
  }

  @Test
  void acceptsThePemWithEscapedLineBreaks() throws Exception {
    var pair = generate("secp256r1");
    var pem = opensslPem(pair);

    assertThat(ApiSigningKey.parse(pem.replace("\n", "\\n")).kid())
        .isEqualTo(ApiSigningKey.parse(pem).kid());
  }

  @Test
  void rejectsAPemWithoutTheEmbeddedPublicKey() throws Exception {
    var pair = generate("secp256r1");
    // O PKCS#8 do JDK não traz a chave pública.
    var pem = pem(pair.getPrivate().getEncoded());

    assertThatThrownBy(() -> ApiSigningKey.parse(pem))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("não traz a chave pública");
  }

  @Test
  void rejectsAPublicKeyThatDoesNotMatch() throws Exception {
    var pair = generate("secp256r1");
    var other = generate("secp256r1");
    var mixed = new KeyPair(other.getPublic(), pair.getPrivate());

    assertThatThrownBy(() -> ApiSigningKey.parse(opensslPem(mixed)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("não corresponde");
  }

  @Test
  void rejectsOtherCurvesAndInvalidContent() throws Exception {
    var p384 = generate("secp384r1");

    assertThatThrownBy(() -> ApiSigningKey.parse(pem(p384.getPrivate().getEncoded())))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("P-256");
    assertThatThrownBy(() -> ApiSigningKey.parse("isto não é uma chave"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ARGOS_SIGNING_KEY")
        .hasMessageNotContaining("isto não é uma chave");
    assertThatThrownBy(() -> ApiSigningKey.parse(pem(new byte[] {1, 2, 3})))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ARGOS_SIGNING_KEY");
  }

  @Test
  void requiresTheKeyUnlessEphemeralIsAllowed() {
    assertThatThrownBy(() -> ApiSigningKey.load("", false))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ARGOS_SIGNING_KEY");
    assertThatThrownBy(() -> ApiSigningKey.load(null, false))
        .isInstanceOf(IllegalStateException.class);

    var first = ApiSigningKey.load(" ", true);
    var second = ApiSigningKey.load(null, true);
    assertThat(first.kid()).isNotEqualTo(second.kid());
  }

  @Test
  void configuredKeyWinsOverEphemeral() throws Exception {
    var pem = opensslPem(generate("secp256r1"));

    assertThat(ApiSigningKey.load(pem, true).kid()).isEqualTo(ApiSigningKey.parse(pem).kid());
  }

  @Test
  void issuesTheProofTokenInEs256() throws Exception {
    var key = ApiSigningKey.generate();
    var issuedAt = Instant.parse("2026-12-03T13:05:50Z");
    var expiresAt = Instant.parse("2026-12-03T15:10:00Z");
    var request =
        new ProofTokenRequest(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), issuedAt, expiresAt);

    var first = SignedJWT.parse(new JwtProofTokens(key).issue(request));
    var second = SignedJWT.parse(new JwtProofTokens(key).issue(request));

    assertThat(first.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.ES256);
    assertThat(first.getHeader().getKeyID()).isEqualTo(key.kid());
    assertThat(first.verify(new ECDSAVerifier(key.publicJwk()))).isTrue();
    assertThat(first.verify(new ECDSAVerifier(ApiSigningKey.generate().publicJwk()))).isFalse();
    var claims = first.getJWTClaimsSet();
    assertThat(claims.getIssuer()).isEqualTo(JwtProofTokens.ISSUER);
    assertThat(claims.getAudience()).containsExactly(JwtProofTokens.AUDIENCE);
    assertThat(claims.getIssueTime().toInstant()).isEqualTo(issuedAt);
    assertThat(claims.getExpirationTime().toInstant()).isEqualTo(expiresAt);
    assertThat(claims.getStringClaim("session_id")).isEqualTo(request.sessionId().toString());
    assertThat(claims.getStringClaim("participation_id"))
        .isEqualTo(request.participationId().toString());
    assertThat(claims.getStringClaim("connection_id")).isEqualTo(request.connectionId().toString());
    assertThat(claims.getJWTID()).isNotEqualTo(second.getJWTClaimsSet().getJWTID());
    assertThatThrownBy(
            () ->
                new ProofTokenRequest(
                    request.sessionId(),
                    request.participationId(),
                    request.connectionId(),
                    expiresAt,
                    issuedAt))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static KeyPair generate(String curve) {
    return TestSigningKeys.generate(curve);
  }

  private static String opensslPem(KeyPair pair) {
    return TestSigningKeys.opensslPem(pair);
  }

  private static String pem(byte[] der) {
    return TestSigningKeys.pem(der);
  }
}
