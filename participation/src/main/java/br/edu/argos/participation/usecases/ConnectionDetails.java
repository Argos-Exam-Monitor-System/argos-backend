package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;

/**
 * Conexão com o computador, para a resposta da API (RF-20).
 *
 * @param awaitingAuthorization a conexão aguarda a autorização da troca de computador (SPEC-028,
 *     seção 7.10, Q-10)
 */
public record ConnectionDetails(
    Connection connection, Computer computer, boolean awaitingAuthorization) {}
