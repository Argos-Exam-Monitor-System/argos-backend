package br.edu.argos.sessions.usecases;

/** Sessão criada e o código em texto, que só aparece nesta resposta e na troca (API-Q-12). */
public record CreatedSession(SessionDetails details, String code) {}
