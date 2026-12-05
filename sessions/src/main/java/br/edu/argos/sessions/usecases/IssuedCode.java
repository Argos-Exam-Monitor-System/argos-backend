package br.edu.argos.sessions.usecases;

import java.time.Instant;

/** Código de ingresso em texto e o instante da geração. */
public record IssuedCode(String code, Instant generatedAt) {}
