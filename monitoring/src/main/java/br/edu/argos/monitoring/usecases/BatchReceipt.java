package br.edu.argos.monitoring.usecases;

import java.time.Instant;

/** Lote publicado e confirmado pelo broker (SPEC-015, seção 7.2). */
public record BatchReceipt(int accepted, Instant receivedAt) {}
