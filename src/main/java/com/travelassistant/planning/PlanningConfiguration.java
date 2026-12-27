package com.travelassistant.planning;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Binds {@code app.planning} and provides the executor for the parallel plan calls. */
@Configuration
@EnableConfigurationProperties(PlanningProperties.class)
public class PlanningConfiguration {

  /**
   * Virtual threads for the parallel calls of a plan. A call that waits on a provider does not hold
   * a platform thread, and the executor is closed when the application stops.
   *
   * @return the executor
   */
  @Bean(name = "planningExecutor")
  ExecutorService planningExecutor() {
    return Executors.newVirtualThreadPerTaskExecutor();
  }
}
