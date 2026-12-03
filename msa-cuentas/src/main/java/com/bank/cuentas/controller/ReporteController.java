package com.bank.cuentas.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bank.cuentas.dto.ReporteEstadoCuentaResponse;
import com.bank.cuentas.service.ReporteService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/reportes")
@Tag(name = "Statements", description = "Account statements")
public class ReporteController {

	private final ReporteService reporteService;

	public ReporteController(ReporteService reporteService) {
		this.reporteService = reporteService;
	}

	@Operation(summary = "Generate an account statement",
			description = "Returns the accounts with movements in the date range, grouped by account.")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Statement generated"),
			@ApiResponse(responseCode = "400", description = "Invalid date range"),
			@ApiResponse(responseCode = "404", description = "Customer or movements not found"),
			@ApiResponse(responseCode = "503", description = "msa-clientes is unavailable") })
	@GetMapping
	public ReporteEstadoCuentaResponse generar(@RequestParam(name = "cliente") String clienteId,
			@RequestParam(name = "fechaInicio") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
			@RequestParam(name = "fechaFin") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin) {
		return reporteService.generar(clienteId, fechaInicio, fechaFin);
	}

}
