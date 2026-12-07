package br.edu.argos.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Emissor OIDC falso para os testes (SPEC-007, seção 9). Publica a configuração OIDC e o JWKS de
 * uma chave RSA gerada no teste, em {@code 127.0.0.1} e porta aleatória. A API usa o decoder de
 * produção apontado para ele. Nenhum dado é real e nenhum token sai do processo de teste.
 */
public final class FakeIssuer implements AutoCloseable {

  public static final String REALM_PATH = "/realms/argos-test";
  public static final String KEY_ID = "chave-de-teste";
  public static final String DEFAULT_ROLES = "default-roles-argos-test";

  private static FakeIssuer shared;

  private final int port;
  private volatile RSAKey key;
  private final RSAKey otherKey;
  private HttpServer server;
  private volatile int jwksStatus = 200;
  private final AtomicInteger jwksRequests = new AtomicInteger();
  private final AtomicInteger transientFailures = new AtomicInteger();

  private FakeIssuer(int port) {
    this.port = port;
    this.key = generate();
    this.otherKey = generate();
  }

  /** Emissor iniciado e compartilhado pelos testes do mesmo processo. */
  public static synchronized FakeIssuer shared() {
    if (shared == null) {
      shared = new FakeIssuer(0).start();
    }
    return shared;
  }

  /** Emissor ainda parado, em uma porta livre reservada agora. */
  public static FakeIssuer stopped() {
    try (var socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      return new FakeIssuer(socket.getLocalPort());
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
  }

  public synchronized FakeIssuer start() {
    try {
      server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
    server.createContext(
        REALM_PATH + "/.well-known/openid-configuration",
        exchange ->
            respond(
                exchange,
                "{\"issuer\":\""
                    + issuer()
                    + "\",\"jwks_uri\":\""
                    + issuer()
                    + "/protocol/openid-connect/certs\"}"));
    server.createContext(
        REALM_PATH + "/protocol/openid-connect/certs",
        exchange -> {
          jwksRequests.incrementAndGet();
          var status =
              transientFailures.getAndUpdate(value -> Math.max(0, value - 1)) > 0
                  ? 503
                  : jwksStatus;
          respond(exchange, status, new JWKSet(key.toPublicJWK()).toString());
        });
    server.start();
    return this;
  }

  public String issuer() {
    var actualPort = server == null ? port : server.getAddress().getPort();
    return "http://127.0.0.1:" + actualPort + REALM_PATH;
  }

  /** Rotação sintética: o token seguinte exige uma chave que o decoder ainda não conhece. */
  public void rotateKey() {
    try {
      key =
          new RSAKeyGenerator(2048)
              .keyID(UUID.randomUUID().toString())
              .keyUse(KeyUse.SIGNATURE)
              .algorithm(JWSAlgorithm.RS256)
              .generate();
    } catch (JOSEException exception) {
      throw new IllegalStateException(exception);
    }
  }

  public void jwksStatus(int status) {
    jwksStatus = status;
  }

  public void failNextJwksRequests(int count) {
    transientFailures.set(count);
  }

  public int jwksRequests() {
    return jwksRequests.get();
  }

  /** Access token válido, como o Keycloak emite. */
  public String accessToken(String subject, String registration, String... realmRoles) {
    return sign(claims(subject, registration, realmRoles).build(), key);
  }

  /** Access token com os ajustes informados nas claims. */
  public String accessToken(Consumer<JWTClaimsSet.Builder> customizer) {
    var builder = claims(UUID.randomUUID().toString(), "90000009", "professor");
    customizer.accept(builder);
    return sign(builder.build(), key);
  }

  /** Mesmo {@code kid}, outra chave: a assinatura não confere. */
  public String accessTokenSignedWithAnotherKey(String subject, String... realmRoles) {
    return sign(claims(subject, "90000009", realmRoles).build(), otherKey);
  }

  /** Claims padrão do access token do Keycloak, com os papéis no realm. */
  public JWTClaimsSet.Builder claims(String subject, String registration, String... realmRoles) {
    var roles = new ArrayList<>(List.of(realmRoles));
    roles.add(DEFAULT_ROLES);
    roles.add("offline_access");
    var now = Instant.now();
    var builder =
        new JWTClaimsSet.Builder()
            .issuer(issuer())
            .subject(subject)
            .jwtID(UUID.randomUUID().toString())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(Duration.ofMinutes(5))))
            .claim("typ", "Bearer")
            .claim("azp", "argos-dashboard")
            .claim("realm_access", Map.of("roles", roles));
    if (registration != null) {
      builder.claim("matricula", registration);
    }
    return builder;
  }

  @Override
  public synchronized void close() {
    if (server != null) {
      server.stop(0);
      server = null;
    }
  }

  private static String sign(JWTClaimsSet claims, RSAKey signingKey) {
    try {
      var jwt =
          new SignedJWT(
              new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(),
              claims);
      jwt.sign(new RSASSASigner(signingKey));
      return jwt.serialize();
    } catch (JOSEException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static RSAKey generate() {
    try {
      return new RSAKeyGenerator(2048)
          .keyID(KEY_ID)
          .keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256)
          .generate();
    } catch (JOSEException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static void respond(HttpExchange exchange, String body) throws IOException {
    respond(exchange, 200, body);
  }

  private static void respond(HttpExchange exchange, int status, String body) throws IOException {
    var bytes = body.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    try (var output = exchange.getResponseBody()) {
      output.write(bytes);
    }
  }
}
