package com.travelassistant.llm;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Binds the {@code app.llm} settings for the service layer. */
@Configuration
@EnableConfigurationProperties(LlmProperties.class)
public class LlmConfiguration {}
