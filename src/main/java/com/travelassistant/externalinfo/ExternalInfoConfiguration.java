package com.travelassistant.externalinfo;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Binds {@code app.external}, refuses start on an unusable enabled source (BR5.x), and publishes
 * the {@link OnlineInfo} contract (C8) for U3 Planning.
 */
@Configuration
@EnableConfigurationProperties(ExternalInfoProperties.class)
public class ExternalInfoConfiguration {

  /**
   * Builds the online-information service from the validated settings.
   *
   * @param properties the {@code app.external} settings
   * @param mapper the JSON mapper
   * @return the service
   * @throws IllegalStateException when an enabled source or the hotel provider is unusable
   */
  @Bean
  OnlineInfo onlineInfo(ExternalInfoProperties properties, JsonMapper mapper) {
    ExternalInfoSettings.validate(properties);
    ExternalHttpTransport transport = new ExternalHttpTransport();
    return new OnlineInfoService(
        ExternalInfoSources.weather(properties.weather(), mapper, transport),
        ExternalInfoSources.hotels(properties.hotels()),
        ExternalInfoSources.attractions(properties.attractions(), mapper, transport));
  }
}
