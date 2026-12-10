/**
 * Atualizações da dashboard (SPEC-018): stream SSE por sessão, consulta dos eventos e marcação de
 * alerta como analisado, compondo os contratos {@code api} dos módulos donos. O estado dos
 * relatórios vem de {@code reports :: api} (SPEC-022, seção 7.8, P-04).
 */
@org.springframework.modulith.ApplicationModule(
    allowedDependencies = {
      "auth :: api",
      "sessions :: api",
      "participation :: api",
      "monitoring :: api",
      "evidence :: api",
      "reports :: api"
    })
package br.edu.argos.realtime;
