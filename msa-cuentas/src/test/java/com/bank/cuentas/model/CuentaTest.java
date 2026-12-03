package com.bank.cuentas.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.bank.cuentas.exception.SaldoNoDisponibleException;

class CuentaTest {

	private static final String CLIENTE_ID = "CLI-TEST";

	private static final String NOMBRE_CLIENTE = "Ana Test";

	private static final String IDENTIFICACION = "12345678";

	private Cuenta cuentaConSaldo(String saldo) {
		return Cuenta.abrir(TipoCuenta.CORRIENTE, new BigDecimal(saldo), CLIENTE_ID, NOMBRE_CLIENTE,
				IDENTIFICACION);
	}

	@Test
	void naceActivaConElSaldoInicial() {
		Cuenta cuenta = cuentaConSaldo("100.00");

		assertThat(cuenta.getEstado()).isEqualTo(EstadoCuenta.ACTIVA);
		assertThat(cuenta.estaActiva()).isTrue();
		assertThat(cuenta.getTipoCuenta()).isEqualTo(TipoCuenta.CORRIENTE);
		assertThat(cuenta.getClienteId()).isEqualTo(CLIENTE_ID);
		assertThat(cuenta.getNombreCliente()).isEqualTo(NOMBRE_CLIENTE);
		assertThat(cuenta.getIdentificacion()).isEqualTo(IDENTIFICACION);
		assertThat(cuenta.getSaldoInicial()).isEqualByComparingTo("100.00");
		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("100.00");
	}

	@Test
	void aplicaIngresoYActualizaElSaldo() {
		Cuenta cuenta = cuentaConSaldo("100.00");

		BigDecimal resultante = cuenta.aplicarMovimiento(new BigDecimal("50.25"));

		assertThat(resultante).isEqualByComparingTo("150.25");
		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("150.25");
	}

	@Test
	void aplicaEgresoYActualizaElSaldo() {
		Cuenta cuenta = cuentaConSaldo("100.00");

		BigDecimal resultante = cuenta.aplicarMovimiento(new BigDecimal("-40.00"));

		assertThat(resultante).isEqualByComparingTo("60.00");
		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("60.00");
	}

	@Test
	void rechazaEgresoQueDejaElSaldoNegativoSinModificarlo() {
		Cuenta cuenta = cuentaConSaldo("100.00");

		assertThatThrownBy(() -> cuenta.aplicarMovimiento(new BigDecimal("-150.00")))
			.isInstanceOf(SaldoNoDisponibleException.class)
			.hasMessage("Saldo no disponible");

		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("100.00");
	}

	@Test
	void permiteEgresoQueDejaElSaldoEnCero() {
		Cuenta cuenta = cuentaConSaldo("100.00");

		BigDecimal resultante = cuenta.aplicarMovimiento(new BigDecimal("-100.00"));

		assertThat(resultante).isEqualByComparingTo("0.00");
		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("0.00");
	}

	@Test
	void redondeaElSaldoInicialADosDecimales() {
		Cuenta cuenta = cuentaConSaldo("10.555");

		assertThat(cuenta.getSaldoInicial()).isEqualByComparingTo("10.56");
		assertThat(cuenta.getSaldoActual()).isEqualByComparingTo("10.56");
	}

}
