/** Distribuição de atualizações da dashboard, futuramente via SSE. */
@org.springframework.modulith.ApplicationModule(
    allowedDependencies = {
      "auth :: api",
      "sessions :: api",
      "participation :: api",
      "monitoring :: api",
      "evidence :: api"
    })
package br.edu.argos.realtime;
