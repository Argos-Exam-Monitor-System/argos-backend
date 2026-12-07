package br.edu.argos.monitoring.http.controllers;

import br.edu.argos.monitoring.config.BusinessMetrics;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Uma recusa por lote que chegou à ingestão MVC; falhas dos filtros JWT não são lotes. */
@Configuration(proxyBeanMethods = false)
class BatchRejectionMetrics implements WebMvcConfigurer, HandlerInterceptor {

  private static final Set<Integer> REJECTIONS = Set.of(400, 403, 404, 409, 422, 429, 503);

  private final BusinessMetrics metrics;

  BatchRejectionMetrics(BusinessMetrics metrics) {
    this.metrics = metrics;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(this).addPathPatterns("/api/v1/connections/*/events");
  }

  @Override
  public void afterCompletion(
      HttpServletRequest request,
      HttpServletResponse response,
      Object handler,
      Exception exception) {
    if (handler instanceof HandlerMethod method
        && method.getBeanType() == EventBatchController.class
        && REJECTIONS.contains(response.getStatus())) {
      metrics.batchRejected();
    }
  }
}
