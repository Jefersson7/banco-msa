package com.bank.cuentas.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;

@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI cuentasOpenApi() {
		return new OpenAPI().info(new Info()
				.title("msa-cuentas API")
				.version("1.0.0")
				.description("Accounts, movements and account statements.")
				.license(new License().name("MIT")));
	}

}
