package com.bank.clientes.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;

@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI clientesOpenApi() {
		return new OpenAPI().info(new Info()
				.title("msa-clientes API")
				.version("1.0.0")
				.description("Customer management: personal data, status and lifecycle.")
				.license(new License().name("MIT")));
	}

}
