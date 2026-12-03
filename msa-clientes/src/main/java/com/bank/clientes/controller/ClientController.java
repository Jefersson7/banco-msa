package com.bank.clientes.controller;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bank.clientes.dto.PatchClientRequest;
import com.bank.clientes.dto.UpdateClientRequest;
import com.bank.clientes.dto.ClientResponse;
import com.bank.clientes.dto.CreateClientRequest;
import com.bank.clientes.service.ClientService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/clientes")
@Tag(name = "Clients", description = "Customer management")
public class ClientController {

	private final ClientService clientService;

	public ClientController(ClientService clientService) {
		this.clientService = clientService;
	}

	@Operation(summary = "Create a customer",
			description = "Creates a customer and asynchronously opens a checking account in msa-cuentas.")
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Customer created"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "409", description = "Identification already exists") })
	@PostMapping
	public ResponseEntity<ClientResponse> create(@Valid @RequestBody CreateClientRequest request) {
		ClientResponse created = clientService.create(request);
		return ResponseEntity.created(URI.create("/clientes/" + created.clientId())).body(created);
	}

	@Operation(summary = "List customers")
	@GetMapping
	public Page<ClientResponse> findAll(@PageableDefault(size = 20, sort = "id") Pageable pageable) {
		return clientService.findAll(pageable);
	}

	@Operation(summary = "Get a customer by clientId")
	@ApiResponse(responseCode = "404", description = "Customer not found")
	@GetMapping("/{clientId}")
	public ClientResponse findByClientId(@PathVariable String clientId) {
		return clientService.findByClientId(clientId);
	}

	@Operation(summary = "Replace customer data")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Customer updated"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "404", description = "Customer not found"),
			@ApiResponse(responseCode = "409", description = "Identification already exists") })
	@PutMapping("/{clientId}")
	public ClientResponse update(@PathVariable String clientId,
			@Valid @RequestBody UpdateClientRequest request) {
		return clientService.update(clientId, request);
	}

	@Operation(summary = "Partially update customer data")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Customer updated"),
			@ApiResponse(responseCode = "400", description = "Invalid request"),
			@ApiResponse(responseCode = "404", description = "Customer not found"),
			@ApiResponse(responseCode = "409", description = "Identification already exists") })
	@PatchMapping("/{clientId}")
	public ClientResponse updatePartially(@PathVariable String clientId,
			@Valid @RequestBody PatchClientRequest request) {
		return clientService.updatePartially(clientId, request);
	}

	@Operation(summary = "Deactivate a customer",
			description = "Logical deletion: the customer becomes INACTIVO and active accounts are deactivated asynchronously.")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Customer deactivated"),
			@ApiResponse(responseCode = "404", description = "Customer not found") })
	@DeleteMapping("/{clientId}")
	public ResponseEntity<Void> deactivate(@PathVariable String clientId) {
		clientService.deactivate(clientId);
		return ResponseEntity.noContent().build();
	}

}
