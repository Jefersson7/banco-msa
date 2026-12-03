package com.bank.cuentas.controller;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bank.cuentas.dto.UpdateMovementRequest;
import com.bank.cuentas.dto.CreateMovementRequest;
import com.bank.cuentas.dto.MovementResponse;
import com.bank.cuentas.service.MovementService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/movimientos")
@Tag(name = "Movements", description = "Account movements")
public class MovementController {

	private final MovementService movementService;

	public MovementController(MovementService movementService) {
		this.movementService = movementService;
	}

	@Operation(summary = "Register a movement",
			description = "Registers an INGRESO or EGRESO and updates the account balance in the same transaction.")
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Movement registered"),
			@ApiResponse(responseCode = "400", description = "Invalid request or movement type/sign mismatch"),
			@ApiResponse(responseCode = "404", description = "Account not found"),
			@ApiResponse(responseCode = "409", description = "Account is not active"),
			@ApiResponse(responseCode = "422", description = "Insufficient balance") })
	@PostMapping
	public ResponseEntity<MovementResponse> create(@Valid @RequestBody CreateMovementRequest request) {
		MovementResponse created = movementService.create(request);
		return ResponseEntity.created(URI.create("/movimientos/" + created.id())).body(created);
	}

	@Operation(summary = "List movements", description = "Paginated list with an optional account filter.")
	@GetMapping
	public Page<MovementResponse> findAll(@RequestParam(name = "cuenta", required = false) String accountNumber,
			@PageableDefault(size = 20, sort = "id") Pageable pageable) {
		return movementService.findAll(accountNumber, pageable);
	}

	@Operation(summary = "Get a movement by id")
	@ApiResponse(responseCode = "404", description = "Movement not found")
	@GetMapping("/{id}")
	public MovementResponse findById(@PathVariable Long id) {
		return movementService.findById(id);
	}

	@Operation(summary = "Update movement metadata",
			description = "Only the date and reference can change. Accounting data is immutable.")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Movement updated"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "404", description = "Movement not found"),
			@ApiResponse(responseCode = "409", description = "The movement value cannot be changed") })
	@PutMapping("/{id}")
	public MovementResponse update(@PathVariable Long id,
			@Valid @RequestBody UpdateMovementRequest request) {
		return movementService.update(id, request);
	}

}
