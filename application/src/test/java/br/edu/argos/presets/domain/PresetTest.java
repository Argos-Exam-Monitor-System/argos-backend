package br.edu.argos.presets.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Regras de autoria, cópia e exclusão do preset (RN-20; PD-08 do Plano v5.6). */
class PresetTest {

  private static final Instant CREATED = Instant.parse("2026-12-03T10:00:00Z");
  private static final Instant LATER = Instant.parse("2026-12-03T11:00:00Z");
  private static final UUID AUTHOR = UUID.randomUUID();
  private static final UUID OTHER = UUID.randomUUID();
  private static final UUID CATALOG_ITEM = UUID.randomUUID();

  @Test
  void onlyTheTeacherAuthorOwnsThePreset() {
    var preset = Preset.create(AUTHOR, draft("Preset"), CREATED);
    var system =
        new Preset(
            UUID.randomUUID(),
            "Sistema",
            AuthorType.SYSTEM,
            null,
            null,
            List.of(),
            CREATED,
            null,
            null);

    assertThat(preset.isAuthoredBy(AUTHOR)).isTrue();
    assertThat(preset.isAuthoredBy(OTHER)).isFalse();
    assertThat(system.isAuthoredBy(AUTHOR)).isFalse();
    assertThatThrownBy(
            () ->
                new Preset(
                    UUID.randomUUID(),
                    "X",
                    AuthorType.SYSTEM,
                    AUTHOR,
                    null,
                    List.of(),
                    CREATED,
                    null,
                    null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void editKeepsTheRecordAndCopyRegistersTheOrigin() {
    var preset = Preset.create(AUTHOR, draft("Original"), CREATED);

    var edited = preset.edit(draft("Editado"), LATER);
    var copy = preset.copyEditedBy(OTHER, draft("Cópia editada"), LATER);

    assertThat(edited.id()).isEqualTo(preset.id());
    assertThat(edited.createdAt()).isEqualTo(CREATED);
    assertThat(edited.updatedAt()).isEqualTo(LATER);
    assertThat(edited.items()).extracting(PresetItem::id).doesNotContainAnyElementsOf(ids(preset));
    assertThat(copy.id()).isNotEqualTo(preset.id());
    assertThat(copy.authorId()).isEqualTo(OTHER);
    assertThat(copy.originPresetId()).isEqualTo(preset.id());
    assertThat(copy.updatedAt()).isNull();
  }

  @Test
  void copyKeepsTheItemsWithNewIdsAndFitsTheNameColumn() {
    var longName = "a".repeat(Preset.NAME_LENGTH);
    var preset = Preset.create(AUTHOR, draft(longName), CREATED);

    var copy = preset.copyFor(OTHER, LATER);

    assertThat(copy.name()).hasSize(Preset.NAME_LENGTH).endsWith(Preset.COPY_SUFFIX);
    assertThat(Preset.copyName("Prova")).isEqualTo("Prova (cópia)");
    assertThat(copy.items())
        .extracting(PresetItem::catalogItemId)
        .containsExactly(CATALOG_ITEM, null);
    assertThat(copy.items()).extracting(PresetItem::id).doesNotContainAnyElementsOf(ids(preset));
  }

  @Test
  void deleteIsLogical() {
    var preset = Preset.create(AUTHOR, draft("Preset"), CREATED);

    var deleted = preset.delete(LATER);

    assertThat(deleted.isDeleted()).isTrue();
    assertThat(deleted.deletedAt()).isEqualTo(LATER);
    assertThat(deleted.items()).isEqualTo(preset.items());
  }

  private static PresetDraft draft(String name) {
    return new PresetDraft(
        name,
        List.of(
            new PresetDraft.ItemDraft(CATALOG_ITEM, null),
            new PresetDraft.ItemDraft(null, new FreeItem(FreeItemType.PROGRAM, "a.exe"))));
  }

  private static List<UUID> ids(Preset preset) {
    return preset.items().stream().map(PresetItem::id).toList();
  }
}
