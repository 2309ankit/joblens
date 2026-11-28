package com.ankit.joblens.applicationagent;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(ApplicationAgentProperties.class)
public class ApplicationAgentConfiguration {

  @Bean
  ApplicationAgentPlanner applicationAgentPlanner(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      ApplicationAgentProperties properties) {
    return new NebiusApplicationAgentPlanner(webClientBuilder, objectMapper, properties);
  }

  @Bean
  CoverLetterGenerator coverLetterGenerator(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      ApplicationAgentProperties properties) {
    return new NebiusCoverLetterGenerator(webClientBuilder, objectMapper, properties);
  }

  @Bean
  CoverLetterRepository coverLetterRepository(NamedParameterJdbcTemplate jdbc) {
    return new CoverLetterRepository(jdbc);
  }

  @Bean
  CoverLetterPdfRenderer coverLetterPdfRenderer() {
    return new CoverLetterPdfRenderer();
  }

  @Bean
  CoverLetterService coverLetterService(
      CoverLetterRepository repository,
      CoverLetterGenerator generator,
      CoverLetterPdfRenderer pdfRenderer,
      ApplicationAgentProperties properties,
      ObjectMapper objectMapper) {
    return new CoverLetterService(repository, generator, pdfRenderer, properties, objectMapper);
  }
}
