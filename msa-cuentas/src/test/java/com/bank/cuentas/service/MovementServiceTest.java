package com.bank.cuentas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.bank.cuentas.dto.CreateMovementRequest;
import com.bank.cuentas.dto.UpdateMovementRequest;
import com.bank.cuentas.exception.BusinessRuleException;
import com.bank.cuentas.model.Cuenta;
import com.bank.cuentas.model.EstadoCuenta;
import com.bank.cuentas.model.Movimiento;
import com.bank.cuentas.model.TipoCuenta;
import com.bank.cuentas.model.TipoMovimiento;
import com.bank.cuentas.repository.AccountRepository;
import com.bank.cuentas.repository.MovementRepository;

@ExtendWith(MockitoExtension.class)
class MovementServiceTest {

	private static final String NUMERO_CUENTA = "0000000001";

	@Mock
	private MovementRepository movementRepository;

	@Mock
	private AccountRepository accountRepository;

	@InjectMocks
	private MovementService movementService;

	private Cuenta cuenta;

	@BeforeEach
	void setUp() {
		cuenta = Cuenta.abrir(TipoCuenta.CORRIENTE, new BigDecimal("100.00"), "CLI-1", "Ana", "12345678");
	}

	private void givenCuenta(Cuenta value) {
		when(accountRepository.findByAccountNumberForUpdate(NUMERO_CUENTA)).thenReturn(Optional.of(value));
	}

	private CreateMovementRequest movimiento(TipoMovimiento tipo, String valor) {
		return new CreateMovementRequest(NUMERO_CUENTA, tipo, new BigDecimal(valor), null, "referencia");
	}

	@Test
	void rechazaValorCero() {
		givenCuenta(cuenta);

		assertThatThrownBy(() -> movementService.create(movimiento(TipoMovimiento.INGRESO, "0.00")))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("VALOR_INVALIDO");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
			});
	}

	@Test
	void rechazaIngresoConValorNegativo() {
		givenCuenta(cuenta);

		assertThatThrownBy(() -> movementService.create(movimiento(TipoMovimiento.INGRESO, "-10.00")))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("TIPO_MOVIMIENTO_INVALIDO");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
			});
	}

	@Test
	void rechazaEgresoConValorPositivo() {
		givenCuenta(cuenta);

		assertThatThrownBy(() -> movementService.create(movimiento(TipoMovimiento.EGRESO, "10.00")))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("TIPO_MOVIMIENTO_INVALIDO");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
			});
	}

	@Test
	void rechazaMovimientoEnCuentaInactiva() {
		cuenta.cambiarEstado(EstadoCuenta.INACTIVA);
		givenCuenta(cuenta);

		assertThatThrownBy(() -> movementService.create(movimiento(TipoMovimiento.INGRESO, "10.00")))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("CUENTA_NO_ACTIVA");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
			});
	}

	@Test
	void registraMovimientoYActualizaElSaldoDeLaCuenta() {
		givenCuenta(cuenta);
		when(movementRepository.save(any(Movimiento.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = movementService.create(movimiento(TipoMovimiento.INGRESO, "50.00"));

		assertThat(response.saldo()).isEqualByComparingTo("150.00");
		assertThat(response.tipoMovimiento()).isEqualTo(TipoMovimiento.INGRESO);
		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("150.00");
	}

	@Test
	void rechazaCambioDelValorDeUnMovimientoRegistrado() {
		Movimiento movimiento = Movimiento.registrar(cuenta, TipoMovimiento.INGRESO,
				new BigDecimal("100.00"), new BigDecimal("100.00"), LocalDateTime.now(), "referencia");
		when(movementRepository.findById(1L)).thenReturn(Optional.of(movimiento));

		UpdateMovementRequest request = new UpdateMovementRequest(null, "otra", new BigDecimal("50.00"));

		assertThatThrownBy(() -> movementService.update(1L, request))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("MOVIMIENTO_NO_MODIFICABLE");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
			});
	}

}
