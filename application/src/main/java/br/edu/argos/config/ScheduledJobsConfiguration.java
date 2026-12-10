package br.edu.argos.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration(proxyBeanMethods = false)
class ScheduledJobsConfiguration {

  @Bean(name = "scheduledJobsClock", defaultCandidate = false)
  Clock scheduledJobsClock() {
    return Clock.systemUTC();
  }

  @Bean(name = "t29Scheduler", defaultCandidate = false)
  ThreadPoolTaskScheduler t29Scheduler() {
    var scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(2);
    scheduler.setThreadNamePrefix("argos-t29-");
    return scheduler;
  }
}
