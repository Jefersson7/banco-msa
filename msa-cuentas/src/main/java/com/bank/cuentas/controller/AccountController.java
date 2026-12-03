package com.bank.cuentas.controller;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bank.cuentas.dto.UpdateAccountRequest;
import com.bank.cuentas.dto.AccountResponse;
import com.bank.cuentas.dto.AccountsUpdatedResponse;
import com.bank.cuentas.dto.CreateAccountRequest;
import com.bank.cuentas.dto.PatchAccountRequest;
import com.bank.cuentas.service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/cuentas")
@Tag(name = "Accounts", description = "Account management")
public class AccountController {

	private final AccountService accountService;

	public AccountController(AccountService accountService) {
		this.accountService = accountService;
	}

	@Operation(summary = "Create an account",
			description = "Verifies in msa-clientes that the customer exists and is active before opening the account.")
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Account created"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "404", description = "Customer not found"),
			@ApiResponse(responseCode = "409", description = "Customer is inactive"),
			@ApiResponse(responseCode = "503", description = "msa-clientes is unavailable") })
	@PostMapping
	public ResponseEntity<AccountResponse> create(@Valid @RequestBody CreateAccountRequest request) {
		AccountResponse created = accountService.create(request);
		return ResponseEntity.created(URI.create("/cuentas/" + created.numeroCuenta())).body(created);
	}

	@Operation(summary = "Update the accounts of a customer",
			description = "Bulk update of the status of a customer's active accounts.")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Accounts updated"),
			@ApiResponse(responseCode = "400", description = "Invalid request") })
	@PatchMapping
	public AccountsUpdatedResponse updateByClientId(
			@RequestParam(name = "clienteId") String clientId,
			@RequestBody PatchAccountRequest request) {
		return accountService.updateByClientId(clientId, request);
	}

	@Operation(summary = "List accounts", description = "Paginated list with an optional customer filter.")
	@GetMapping
	public Page<AccountResponse> findAll(@RequestParam(name = "clienteId", required = false) String clientId,
			@PageableDefault(size = 20, sort = "id") Pageable pageable) {
		return accountService.findAll(clientId, pageable);
	}

	@Operation(summary = "Get an account by account number")
	@ApiResponse(responseCode = "404", description = "Account not found")
	@GetMapping("/{accountNumber}")
	public AccountResponse findByAccountNumber(@PathVariable String accountNumber) {
		return accountService.findByAccountNumber(accountNumber);
	}

	@Operation(summary = "Partially update an account",
			description = "Updates the account type and/or status. The balance is not changed here.")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Account updated"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "404", description = "Account not found") })
	@PatchMapping("/{accountNumber}")
	public AccountResponse updatePartially(@PathVariable String accountNumber,
			@RequestBody PatchAccountRequest request) {
		return accountService.updatePartially(accountNumber, request);
	}

	@Operation(summary = "Replace account data",
			description = "Updates the account type and status. The balance is not changed here.")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Account updated"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "404", description = "Account not found") })
	@PutMapping("/{accountNumber}")
	public AccountResponse update(@PathVariable String accountNumber,
			@Valid @RequestBody UpdateAccountRequest request) {
		return accountService.update(accountNumber, request);
	}

}