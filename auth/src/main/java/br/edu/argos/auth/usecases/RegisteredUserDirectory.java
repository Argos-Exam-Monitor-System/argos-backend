package br.edu.argos.auth.usecases;

import br.edu.argos.auth.api.AuthenticatedUser;
import br.edu.argos.auth.api.CurrentUser;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserProfile;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.auth.persistence.entities.Usuario;
import br.edu.argos.auth.persistence.repositories.UsuarioRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro do usuário autenticado em {@code Usuarios} no primeiro acesso (SPEC-010, seção 7.4).
 * Guarda somente o {@code sub}, a matrícula e o nome: o email do token não é gravado. O nome não é
 * atualizado depois do registro; a sincronização com o SUAP é da T33.
 */
@Service
class RegisteredUserDirectory implements UserDirectory {

  static final int SUBJECT_LENGTH = 100;
  static final int REGISTRATION_LENGTH = 30;
  static final int NAME_LENGTH = 150;

  private static final Logger LOGGER = LoggerFactory.getLogger(RegisteredUserDirectory.class);

  private final CurrentUser currentUser;
  private final UsuarioRepository usuarios;

  RegisteredUserDirectory(CurrentUser currentUser, UsuarioRepository usuarios) {
    this.currentUser = currentUser;
    this.usuarios = usuarios;
  }

  @Override
  @Transactional
  public Optional<UserSummary> registerCurrentUser() {
    return currentUser.get().flatMap(this::register);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<UserSummary> findCurrentUser() {
    return currentUser
        .get()
        .flatMap(user -> usuarios.findByIdentitySubject(user.subject()))
        .map(RegisteredUserDirectory::summary);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<String> findSubject(UUID id) {
    return usuarios.findById(id).map(Usuario::getIdentitySubject);
  }

  @Override
  @Transactional(readOnly = true)
  public List<UUID> findIdsByName(String name) {
    return usuarios.findIdsByName(name);
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, UserSummary> findByIds(Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return usuarios.findAllById(Set.copyOf(ids)).stream()
        .map(RegisteredUserDirectory::summary)
        .collect(Collectors.toUnmodifiableMap(UserSummary::id, Function.identity()));
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, UserProfile> findProfilesByIds(Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return usuarios.findAllById(Set.copyOf(ids)).stream()
        .map(
            usuario ->
                new UserProfile(usuario.getId(), usuario.getMatricula(), usuario.getNomeCompleto()))
        .collect(Collectors.toUnmodifiableMap(UserProfile::id, Function.identity()));
  }

  private Optional<UserSummary> register(AuthenticatedUser user) {
    var existing = usuarios.findByIdentitySubject(user.subject());
    if (existing.isPresent()) {
      return existing.map(RegisteredUserDirectory::summary);
    }
    var registration = user.registrationIfPresent().map(String::strip).orElse("");
    if (user.subject().length() > SUBJECT_LENGTH
        || registration.isEmpty()
        || registration.length() > REGISTRATION_LENGTH) {
      LOGGER.warn("Usuário não registrado: o token não traz uma matrícula válida.");
      return Optional.empty();
    }
    var name =
        user.nameIfPresent()
            .map(String::strip)
            .filter(text -> !text.isEmpty())
            .orElse(registration);
    usuarios.insertIfAbsent(
        UUID.randomUUID(), user.subject(), registration, truncate(name), Instant.now());
    var registered = usuarios.findByIdentitySubject(user.subject());
    if (registered.isEmpty()) {
      LOGGER.warn("Usuário não registrado: a matrícula do token já pertence a outro usuário.");
    }
    return registered.map(RegisteredUserDirectory::summary);
  }

  private static UserSummary summary(Usuario usuario) {
    return new UserSummary(usuario.getId(), usuario.getNomeCompleto());
  }

  /** Corta no limite da coluna sem separar um par de surrogates. */
  private static String truncate(String name) {
    if (name.codePointCount(0, name.length()) <= NAME_LENGTH) {
      return name;
    }
    return name.substring(0, name.offsetByCodePoints(0, NAME_LENGTH));
  }
}
