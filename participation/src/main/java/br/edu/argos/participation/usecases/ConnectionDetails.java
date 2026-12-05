package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;

/** Conexão com o computador, para a resposta da API (RF-20). */
public record ConnectionDetails(Connection connection, Computer computer) {}
