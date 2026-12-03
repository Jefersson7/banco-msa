package com.bank.cuentas.model;

/**
 * Tipo del movimiento. Se recibe en la API y debe concordar con el signo del
 * valor: positivo para un ingreso y negativo para un egreso. El cero no es un
 * movimiento valido. Se persiste para poder listar y reportar por tipo sin
 * recalcularlo en cada consulta.
 */
public enum TipoMovimiento {
	INGRESO,
	EGRESO
}