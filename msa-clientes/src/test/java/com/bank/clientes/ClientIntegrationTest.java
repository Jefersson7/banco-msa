package com.bank.clientes;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.bank.clientes.notification.AccountNotifier;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Import(TestcontainersConfiguration.class)
class ClientIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@MockitoBean
	private AccountNotifier accountNotifier;

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("delete from cliente");
		jdbcTemplate.update("delete from persona");
	}

	private String clienteJson(String identificacion) {
		return """
				{
				  "nombre": "Ana Integracion",
				  "genero": "FEMENINO",
				  "edad": 30,
				  "identificacion": "%s",
				  "direccion": "Calle 1",
				  "telefono": "3001234567",
				  "password": "clave-segura"
				}
				""".formatted(identificacion);
	}

	@Test
	void rechazaIdentificacionDuplicada() throws Exception {
		mockMvc.perform(post("/clientes")
				.contentType(MediaType.APPLICATION_JSON)
				.content(clienteJson("900000001")))
			.andExpect(status().isCreated());

		mockMvc.perform(post("/clientes")
				.contentType(MediaType.APPLICATION_JSON)
				.content(clienteJson("900000001")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code", is("IDENTIFICACION_DUPLICADA")));
	}

	@Test
	void rechazaRequestInvalido() throws Exception {
		mockMvc.perform(post("/clientes")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code", is("VALIDACION")));
	}

	@Test
	void daDeBajaClienteYLoDejaInactivo() throws Exception {
		MvcResult result = mockMvc.perform(post("/clientes")
				.contentType(MediaType.APPLICATION_JSON)
				.content(clienteJson("900000002")))
			.andExpect(status().isCreated())
			.andReturn();

		String clientId = JsonPath.read(result.getResponse().getContentAsString(), "$.clientId");

		mockMvc.perform(delete("/clientes/{clientId}", clientId))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/clientes/{clientId}", clientId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.estado", is("INACTIVO")));
	}

	@Test
	void devuelveNotFoundParaClienteInexistente() throws Exception {
		mockMvc.perform(get("/clientes/CLI-NOEXISTE"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code", is("CLIENTE_NO_ENCONTRADO")));
	}

}
