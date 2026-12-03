package com.bank.cuentas;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.bank.cuentas.integration.ClientGateway;
import com.bank.cuentas.model.Cuenta;
import com.bank.cuentas.model.Movimiento;
import com.bank.cuentas.model.TipoCuenta;
import com.bank.cuentas.model.TipoMovimiento;
import com.bank.cuentas.repository.AccountRepository;
import com.bank.cuentas.repository.MovementRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Import(TestcontainersConfiguration.class)
class ReporteIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AccountRepository accountRepository;

	@Autowired
	private MovementRepository movementRepository;

	@MockitoBean
	private ClientGateway clientGateway;

	@BeforeEach
	void setUp() {
		movementRepository.deleteAllInBatch();
		accountRepository.deleteAllInBatch();
	}

	@Test
	void generaElReporteAgrupadoPorCuenta() throws Exception {
		given(clientGateway.verificarClienteExiste("CLI-REPORT"))
			.willReturn(new ClientGateway.ClienteRemoto("CLI-REPORT", "Ana Reporte", "12345678", "ACTIVO"));

		Cuenta corriente = accountRepository.save(Cuenta.abrir(TipoCuenta.CORRIENTE,
				new BigDecimal("150.00"), "CLI-REPORT", "Ana Reporte", "12345678"));
		Cuenta ahorro = accountRepository.save(Cuenta.abrir(TipoCuenta.AHORRO,
				new BigDecimal("500.00"), "CLI-REPORT", "Ana Reporte", "12345678"));

		movementRepository.save(Movimiento.registrar(corriente, TipoMovimiento.INGRESO,
				new BigDecimal("50.00"), new BigDecimal("150.00"),
				LocalDateTime.of(2026, 1, 10, 9, 0), "nomina"));
		movementRepository.save(Movimiento.registrar(ahorro, TipoMovimiento.INGRESO,
				new BigDecimal("100.00"), new BigDecimal("500.00"),
				LocalDateTime.of(2026, 1, 11, 9, 0), "ahorro"));

		mockMvc.perform(get("/reportes")
				.param("cliente", "CLI-REPORT")
				.param("fechaInicio", "2026-01-01")
				.param("fechaFin", "2026-01-31"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.clienteId", is("CLI-REPORT")))
			.andExpect(jsonPath("$.nombreCliente", is("Ana Reporte")))
			.andExpect(jsonPath("$.cuentas", hasSize(2)))
			.andExpect(jsonPath("$.cuentas[0].numeroCuenta", is(corriente.getNumeroCuenta())))
			.andExpect(jsonPath("$.cuentas[0].saldoActual", is(150.00)))
			.andExpect(jsonPath("$.cuentas[0].movimientos", hasSize(1)))
			.andExpect(jsonPath("$.cuentas[0].movimientos[0].referencia", is("nomina")));
	}

	@Test
	void devuelveNotFoundCuandoNoHayMovimientos() throws Exception {
		given(clientGateway.verificarClienteExiste("CLI-SIN-MOV"))
			.willReturn(new ClientGateway.ClienteRemoto("CLI-SIN-MOV", "Luis", "87654321", "ACTIVO"));

		mockMvc.perform(get("/reportes")
				.param("cliente", "CLI-SIN-MOV")
				.param("fechaInicio", "2026-01-01")
				.param("fechaFin", "2026-01-31"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code", is("MOVIMIENTOS_NO_ENCONTRADOS")));
	}

}
