package br.edu.argos.auth.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "usuarios")
public class Usuario {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "identity_subject", nullable = false, unique = true, length = 100)
  private String identitySubject;

  @Column(name = "matricula", nullable = false, unique = true, length = 30)
  private String matricula;

  @Column(name = "nome_completo", nullable = false, length = 150)
  private String nomeCompleto;

  @Column(name = "email", unique = true, length = 150)
  private String email;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  protected Usuario() {}

  public UUID getId() {
    return id;
  }

  public String getIdentitySubject() {
    return identitySubject;
  }

  public String getMatricula() {
    return matricula;
  }

  public String getNomeCompleto() {
    return nomeCompleto;
  }
}
