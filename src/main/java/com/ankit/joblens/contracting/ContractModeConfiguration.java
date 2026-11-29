package com.ankit.joblens.contracting;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties({ContractModeProperties.class, PayPalInvoiceProperties.class})
public class ContractModeConfiguration {

  @Bean
  ContractProposalRepository contractProposalRepository(NamedParameterJdbcTemplate jdbc) {
    return new ContractProposalRepository(jdbc);
  }

  @Bean
  ContractProposalGenerator contractProposalGenerator(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      ContractModeProperties properties) {
    return new NebiusContractProposalGenerator(webClientBuilder, objectMapper, properties);
  }

  @Bean
  ContractInvoiceGateway contractInvoiceGateway(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      PayPalInvoiceProperties properties) {
    return new PayPalInvoiceClient(webClientBuilder, objectMapper, properties);
  }

  @Bean
  ContractModeService contractModeService(
      ContractModeProperties properties,
      PayPalInvoiceProperties payPalProperties,
      ContractProposalGenerator generator,
      ContractInvoiceGateway invoiceGateway,
      ContractProposalRepository repository,
      PlatformTransactionManager transactionManager) {
    return new ContractModeService(
        properties,
        payPalProperties,
        generator,
        invoiceGateway,
        repository,
        new TransactionTemplate(transactionManager));
  }
}
