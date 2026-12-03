package br.edu.argos.contract.common;

import java.time.Instant;
import java.util.UUID;

/**
 * Valores sintéticos dos exemplos do contrato (SPEC-006). Não representam pessoas, sessões ou
 * chaves reais. As constantes em texto alimentam as anotações; as tipadas, as respostas fixas.
 */
public final class ExampleValues {

  public static final String SESSION_ID = "9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a";
  public static final String PRESET_ID = "8a9b0c1d-2e3f-4a5b-9c6d-7e8f9a0b1c2d";
  public static final String PRESET_COPY_ID = "8a9b0c1d-2e3f-4a5b-9c6d-7e8f9a0b1c3e";
  public static final String PRESET_ITEM_ID = "a0b1c2d3-e4f5-4a6b-8c7d-9e0f1a2b3c4d";
  public static final String PRESET_FREE_ITEM_ID = "a0b1c2d3-e4f5-4a6b-8c7d-9e0f1a2b3c5e";
  public static final String CATALOG_ITEM_ID = "c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7f8";
  public static final String SIGNAL_ITEM_ID = "e3c4d5e6-f708-4192-a314-c5d6e7f8091a";
  public static final String FREE_ITEM_ID = "d2b3c4d5-e6f7-4081-9203-b4c5d6e7f809";
  public static final String TEACHER_ID = "3c2b1a09-8f7e-4d6c-9b5a-493827160504";
  public static final String PARTICIPANT_ID = "2b3c4d5e-6f70-4182-93a4-b5c6d7e8f901";
  public static final String PARTICIPATION_ID = "5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a5b";
  public static final String CONNECTION_ID = "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f";
  public static final String COMPUTER_ID = "6e7f8091-a2b3-4c4d-9e5f-60718293a4b5";
  public static final String EVENT_ID = "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d";
  public static final String RECORD_EVENT_ID = "0f1e2d3c-4b5a-4968-8776-655443322110";
  public static final String EVIDENCE_ID = "6c5b4a39-2817-4f06-9e5d-4c3b2a190807";
  public static final String REPORT_ID = "4e3d2c1b-0a99-4887-b766-554433221100";
  public static final String AUDIT_ENTRY_ID = "7f6e5d4c-3b2a-4190-8f7e-6d5c4b3a2918";
  public static final String STREAM_MESSAGE_ID = "8e7d6c5b-4a39-4281-9f0e-1d2c3b4a5968";

  public static final String CREATED_AT = "2026-12-02T18:00:00Z";
  public static final String UPDATED_AT = "2026-12-02T18:30:00Z";
  public static final String CODE_GENERATED_AT = "2026-12-03T12:50:00Z";
  public static final String NOTICE_ACCEPTED_AT = "2026-12-03T12:58:30Z";
  public static final String REQUESTED_AT = "2026-12-03T12:58:31Z";
  public static final String APPROVED_AT = "2026-12-03T12:59:10Z";
  public static final String STARTED_AT = "2026-12-03T13:00:00Z";
  public static final String RECORD_OCCURRED_AT = "2026-12-03T13:04:58Z";
  public static final String OCCURRED_AT = "2026-12-03T13:05:03Z";
  public static final String RECEIVED_AT = "2026-12-03T13:05:04Z";
  public static final String SERVER_TIME = "2026-12-03T13:05:12Z";
  public static final String REVIEWED_AT = "2026-12-03T13:07:00Z";
  public static final String DEADLINE = "2026-12-03T15:00:00Z";
  public static final String ENDED_AT = "2026-12-03T15:00:00Z";
  public static final String REPORT_REQUESTED_AT = "2026-12-03T15:10:00Z";
  public static final String REPORT_STARTED_AT = "2026-12-03T15:10:05Z";
  public static final String REPORT_GENERATED_AT = "2026-12-03T15:10:40Z";

  public static final String ACCESS_CODE = "K7M2QX";
  public static final String SESSION_TITLE = "Prova 1 de Programação";
  public static final String CLASS_GROUP = "INF3A";
  public static final String TEACHER_NAME = "Professor Exemplo";
  public static final String PARTICIPANT_NAME = "Participante Exemplo";
  public static final String REGISTRATION = "20260000001";
  public static final String HOSTNAME = "LAB01-PC07";
  public static final String COMPUTER_ID_HASH =
      "5f2b9c8e4a1d7f3b6e0c9a8d2f4b1e7c3a6d9f0b2e5c8a1d4f7b0e3c6a9d2f5b";
  public static final String EVIDENCE_SHA256 =
      "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1";
  public static final String REPORT_SHA256 =
      "b4e2d0f8a6c4e2b0d8f6a4c2e0b8d6f4a2c0e8b6d4f2a0c8e6b4d2f0a8c6e4b2";
  public static final String HMAC =
      "9b8a7f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a";
  public static final String RECORD_HMAC =
      "3f7a9c1e5b2d4f6081a3c5e7f9b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5f7";
  public static final String PROOF_TOKEN =
      "eyJhbGciOiJFUzI1NiIsInR5cCI6IkpXVCIsImtpZCI6ImFyZ29zLTIwMjYtMTIifQ"
          + ".eyJpc3MiOiJhcmdvcy1hcGkiLCJhdWQiOiJhcmdvcy1ldmlkZW5jZSIsImp0aSI6IjBlMWQyYzNiLTRhNTkt"
          + "NDY4Ny05NTY0LTczODI5MWEwYjFjMiIsImlhdCI6MTc5NjMwMjc1MCwiZXhwIjoxNzk2MzEwNjAwLCJzZXNz"
          + "aW9uX2lkIjoiOWQ4YzdiNmEtNWY0ZS00ZDNjLThiMmEtMWYwZTlkOGM3YjZhIiwicGFydGljaXBhdGlvbl9p"
          + "ZCI6IjVhOGYwYzJlLTFiM2QtNGU1Zi04YTliLTBjMWQyZTNmNGE1YiIsImNvbm5lY3Rpb25faWQiOiI3YjFk"
          + "M2M1ZS0yZjRhLTRiNmMtOWQ4ZS0wYTFiMmMzZDRlNWYifQ"
          + ".ZXhlbXBsby1kZS1hc3NpbmF0dXJh";
  public static final String PROOF_TOKEN_ID = "0e1d2c3b-4a59-4687-9564-738291a0b1c2";

  /** 2026-12-03T12:59:10Z, aprovação da participação. */
  public static final String PROOF_TOKEN_IAT = "1796302750";

  /** 2026-12-03T15:10:00Z: horário-limite (15:00) mais 10 minutos. */
  public static final String PROOF_TOKEN_EXP = "1796310600";

  public static final String HMAC_KEY = "ZXhlbXBsby1kZS1jaGF2ZS1obWFjLTMyLWJ5dGVzISE=";
  public static final String BLACKLIST_SIGNATURE = "ZXhlbXBsby1kZS1hc3NpbmF0dXJh";
  public static final String KEY_ID = "argos-2026-12";
  public static final String JWK_X = "L4FOjSO3XX_oCiHHSsNJ03kE3wfV-lNLlT50UiizQ4U";
  public static final String JWK_Y = "-FM2kVUNzUF6a94g16MCTWxpAJ__o8mIbGAGyF6YTCY";
  public static final String EVIDENCE_STORAGE_KEY =
      "sessoes/" + SESSION_ID + "/" + PARTICIPATION_ID + "/" + EVIDENCE_ID + ".jpg";

  public static final UUID SESSION = UUID.fromString(SESSION_ID);
  public static final UUID PRESET = UUID.fromString(PRESET_ID);
  public static final UUID PRESET_COPY = UUID.fromString(PRESET_COPY_ID);
  public static final UUID PRESET_ITEM = UUID.fromString(PRESET_ITEM_ID);
  public static final UUID PRESET_FREE_ITEM = UUID.fromString(PRESET_FREE_ITEM_ID);
  public static final UUID CATALOG_ITEM = UUID.fromString(CATALOG_ITEM_ID);
  public static final UUID SIGNAL_ITEM = UUID.fromString(SIGNAL_ITEM_ID);
  public static final UUID FREE_ITEM = UUID.fromString(FREE_ITEM_ID);
  public static final UUID TEACHER = UUID.fromString(TEACHER_ID);
  public static final UUID PARTICIPANT = UUID.fromString(PARTICIPANT_ID);
  public static final UUID PARTICIPATION = UUID.fromString(PARTICIPATION_ID);
  public static final UUID CONNECTION = UUID.fromString(CONNECTION_ID);
  public static final UUID COMPUTER = UUID.fromString(COMPUTER_ID);
  public static final UUID EVENT = UUID.fromString(EVENT_ID);
  public static final UUID RECORD_EVENT = UUID.fromString(RECORD_EVENT_ID);
  public static final UUID EVIDENCE = UUID.fromString(EVIDENCE_ID);
  public static final UUID REPORT = UUID.fromString(REPORT_ID);
  public static final UUID AUDIT_ENTRY = UUID.fromString(AUDIT_ENTRY_ID);

  private ExampleValues() {}

  public static Instant at(String isoInstant) {
    return Instant.parse(isoInstant);
  }
}
