/**
 * Atualizações da dashboard (SPEC-018): stream SSE por sessão, consulta dos eventos e marcação de
 * alerta como analisado, compondo os contratos {@code api} dos módulos donos.
 */
@org.springframework.modulith.ApplicationModule(
    allowedDependencies = {
      "auth :: api",
      "sessions :: api",
      "participation :: api",
      "monitoring :: api",
      "evidence :: api"
    })
package br.edu.argos.realtime;
