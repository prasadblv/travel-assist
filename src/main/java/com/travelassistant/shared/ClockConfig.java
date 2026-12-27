package com.travelassistant.shared;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Provides the UTC clock used for every time decision, so tests can fix time. */
@Configuration
public class ClockConfig {

  /**
   * Returns the system UTC clock.
   *
   * @return the clock
   */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
