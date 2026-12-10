package br.edu.argos.presets.domain;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Preset de blacklist compartilhado (RF-08, RF-09, RF-10, RN-20).
 *
 * <p>Qualquer professor ou coordenador usa qualquer preset. Somente o autor altera o próprio
 * preset; a edição feita por outro usuário gera uma cópia dele, com a origem registrada. A exclusão
 * é lógica e não alcança as sessões já criadas, que guardam a cópia das regras (PD-08 do Plano
 * v5.6).
 *
 * @param authorId {@code Usuarios.id} do autor; {@code null} nos presets do sistema
 * @param originPresetId preset do qual este é cópia; {@code null} quando não é cópia
 * @param deletedAt instante da exclusão lógica; {@code null} enquanto disponível
 */
public record Preset(
    UUID id,
    String name,
    AuthorType authorType,
    UUID authorId,
    UUID originPresetId,
    List<PresetItem> items,
    Instant createdAt,
    Instant updatedAt,
    Instant deletedAt) {

  /** Tamanho de {@code PresetsBlacklist.nome}. */
  public static final int NAME_LENGTH = 150;

  /** Sufixo do nome da cópia feita por {@code POST /presets/{id}/copy}. */
  public static final String COPY_SUFFIX = " (cópia)";

  public Preset {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(authorType, "authorType");
    Objects.requireNonNull(createdAt, "createdAt");
    if ((authorType == AuthorType.TEACHER) == (authorId == null)) {
      throw new IllegalArgumentException("Preset de professor exige autor; o do sistema, não.");
    }
    items = List.copyOf(items);
  }

  /** Preset novo do usuário (RF-08). */
  public static Preset create(UUID authorId, PresetDraft draft, Instant now) {
    return new Preset(
        UUID.randomUUID(),
        draft.name(),
        AuthorType.TEACHER,
        authorId,
        null,
        draft.toItems(),
        now,
        null,
        null);
  }

  /** O usuário é o autor. Ninguém é autor de um preset do sistema. */
  public boolean isAuthoredBy(UUID userId) {
    return authorType == AuthorType.TEACHER && authorId.equals(userId);
  }

  /**
   * O nome informado é o deste preset, sem diferenciar maiúsculas e sem os espaços das pontas
   * (SPEC-030, P-03).
   */
  public boolean hasSameName(String other) {
    return other != null
        && name.strip().toLowerCase(Locale.ROOT).equals(other.strip().toLowerCase(Locale.ROOT));
  }

  public boolean isDeleted() {
    return deletedAt != null;
  }

  /** Alteração do próprio preset, no mesmo registro. Sessões já criadas não mudam (PD-08). */
  public Preset edit(PresetDraft draft, Instant now) {
    return new Preset(
        id,
        draft.name(),
        authorType,
        authorId,
        originPresetId,
        draft.toItems(),
        createdAt,
        now,
        deletedAt);
  }

  /** Edição feita por quem não é o autor: cópia do usuário com o conteúdo editado (RN-20). */
  public Preset copyEditedBy(UUID userId, PresetDraft draft, Instant now) {
    return new Preset(
        UUID.randomUUID(),
        draft.name(),
        AuthorType.TEACHER,
        userId,
        id,
        draft.toItems(),
        now,
        null,
        null);
  }

  /** Cópia do usuário com os mesmos itens e o nome com {@value #COPY_SUFFIX} (RN-20). */
  public Preset copyFor(UUID userId, Instant now) {
    return new Preset(
        UUID.randomUUID(),
        copyName(name),
        AuthorType.TEACHER,
        userId,
        id,
        items.stream().map(PresetItem::withNewId).toList(),
        now,
        null,
        null);
  }

  /** Exclusão lógica: o preset sai das listas e das novas sessões (PD-08). */
  public Preset delete(Instant now) {
    return new Preset(
        id, name, authorType, authorId, originPresetId, items, createdAt, updatedAt, now);
  }

  static String copyName(String name) {
    var room = NAME_LENGTH - COPY_SUFFIX.length();
    var base =
        name.codePointCount(0, name.length()) <= room
            ? name
            : name.substring(0, name.offsetByCodePoints(0, room));
    return base + COPY_SUFFIX;
  }
}
