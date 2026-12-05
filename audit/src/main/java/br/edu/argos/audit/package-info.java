/** Trilha institucional de auditoria (T52; SPEC-027). */
@org.springframework.modulith.ApplicationModule(
    allowedDependencies = {"sessions :: api", "participation :: api", "reports :: api"})
package br.edu.argos.audit;
