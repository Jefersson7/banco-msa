package com.bank.cuentas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import com.bank.cuentas.dto.ReporteEstadoCuentaResponse;
import com.bank.cuentas.exception.BusinessRuleException;
import com.bank.cuentas.integration.ClientGateway;
import com.bank.cuentas.model.Cuenta;
import com.bank.cuentas.model.Movimiento;
import com.bank.cuentas.model.TipoCuenta;
import com.bank.cuentas.model.TipoMovimiento;
import com.bank.cuentas.repository.MovementRepository;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

	private static final String CLIENTE_ID = "CLI-1";

	@Mock
	private MovementRepository movementRepository;

	@Mock
	private ClientGateway clientGateway;

	@InjectMocks
	private ReporteService reporteService;

	@Test
	void rechazaRangoConFechaInicioPosteriorALaFin() {
		assertThatThrownBy(() -> reporteService.generar(CLIENTE_ID, LocalDate.of(2026, 2, 1),
				LocalDate.of(2026, 1, 31)))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("RANGO_INVALIDO");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
			});
	}

	@Test
	void rechazaCuandoNoHayMovimientosEnElRango() {
		when(clientGateway.verificarClienteExiste(CLIENTE_ID))
			.thenReturn(new ClientGateway.ClienteRemoto(CLIENTE_ID, "Ana", "12345678", "ACTIVO"));
		when(movementRepository.findByClientAndFechaBetween(eq(CLIENTE_ID), any(LocalDateTime.class),
				any(LocalDateTime.class)))
			.thenReturn(List.of());

		assertThatThrownBy(() -> reporteService.generar(CLIENTE_ID, LocalDate.of(2026, 1, 1),
				LocalDate.of(2026, 1, 31)))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("MOVIMIENTOS_NO_ENCONTRADOS");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
			});
	}

	@Test
	void agrupaLosMovimientosPorCuentaConservandoElOrden() {
		when(clientGateway.verificarClienteExiste(CLIENTE_ID))
			.thenReturn(new ClientGateway.ClienteRemoto(CLIENTE_ID, "Ana", "12345678", "ACTIVO"));

		Cuenta corriente = cuenta("0000000001", TipoCuenta.CORRIENTE, "150.00");
		Cuenta ahorro = cuenta("0000000002", TipoCuenta.AHORRO, "500.00");

		Movimiento nomina = Movimiento.registrar(corriente, TipoMovimiento.INGRESO,
				new BigDecimal("50.00"), new BigDecimal("150.00"),
				LocalDateTime.of(2026, 1, 10, 9, 0), "nomina");
		Movimiento ahorroMovimiento = Movimiento.registrar(ahorro, TipoMovimiento.INGRESO,
				new BigDecimal("100.00"), new BigDecimal("500.00"),
				LocalDateTime.of(2026, 1, 11, 9, 0), "ahorro");

		when(movementRepository.findByClientAndFechaBetween(eq(CLIENTE_ID), any(LocalDateTime.class),
				any(LocalDateTime.class)))
			.thenReturn(List.of(nomina, ahorroMovimiento));

		ReporteEstadoCuentaResponse reporte = reporteService.generar(CLIENTE_ID,
				LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

		assertThat(reporte.clienteId()).isEqualTo(CLIENTE_ID);
		assertThat(reporte.nombreCliente()).isEqualTo("Ana");
		assertThat(reporte.cuentas()).hasSize(2);
		assertThat(reporte.cuentas().get(0).numeroCuenta()).isEqualTo("0000000001");
		assertThat(reporte.cuentas().get(0).tipoCuenta()).isEqualTo(TipoCuenta.CORRIENTE);
		assertThat(reporte.cuentas().get(0).saldoActual()).isEqualByComparingTo("150.00");
		assertThat(reporte.cuentas().get(0).movimientos()).hasSize(1);
		assertThat(reporte.cuentas().get(1).numeroCuenta()).isEqualTo("0000000002");

		verify(movementRepository).findByClientAndFechaBetween(eq(CLIENTE_ID), any(LocalDateTime.class),
				any(LocalDateTime.class));
	}

	private Cuenta cuenta(String numeroCuenta, TipoCuenta tipo, String saldo) {
		Cuenta cuenta = Cuenta.abrir(tipo, new BigDecimal(saldo), CLIENTE_ID, "Ana", "12345678");
		ReflectionTestUtils.setField(cuenta, "numeroCuenta", numeroCuenta);
		return cuenta;
	}

}
