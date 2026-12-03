package com.bank.clientes.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import com.bank.clientes.dto.CreateClientRequest;
import com.bank.clientes.dto.PatchClientRequest;
import com.bank.clientes.event.ClientDeactivatedEvent;
import com.bank.clientes.event.ClientRegisteredEvent;
import com.bank.clientes.exception.BusinessRuleException;
import com.bank.clientes.model.Cliente;
import com.bank.clientes.model.DatosPersona;
import com.bank.clientes.model.EstadoCliente;
import com.bank.clientes.model.Genero;
import com.bank.clientes.repository.ClientRepository;
import com.bank.clientes.security.PasswordHasher;

@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

	@Mock
	private ClientRepository clientRepository;

	@Mock
	private PasswordHasher passwordHasher;

	@Mock
	private ApplicationEventPublisher eventPublisher;

	@InjectMocks
	private ClientService clientService;

	private CreateClientRequest createRequest(String identificacion) {
		return new CreateClientRequest("Ana Perez", Genero.FEMENINO, 30, identificacion,
				"Calle 1", "3001234567", "clave-segura");
	}

	private Cliente cliente(String clientId) {
		DatosPersona datos = new DatosPersona("Ana Perez", Genero.FEMENINO, 30, "12345678",
				"Calle 1", "3001234567");
		return new Cliente(datos, clientId, "hash", LocalDateTime.of(2026, 1, 1, 9, 0));
	}

	@Test
	void rechazaIdentificacionDuplicadaAlCrear() {
		when(clientRepository.countByIdentification("12345678")).thenReturn(1L);

		assertThatThrownBy(() -> clientService.create(createRequest("12345678")))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("IDENTIFICACION_DUPLICADA");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
			});

		verify(clientRepository, never()).save(any(Cliente.class));
	}

	@Test
	void creaClienteYPublicaEventoDeAlta() {
		when(clientRepository.countByIdentification("12345678")).thenReturn(0L);
		when(clientRepository.existsByClientId(anyString())).thenReturn(false);
		when(passwordHasher.hashPassword("clave-segura")).thenReturn("hash");
		when(clientRepository.save(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = clientService.create(createRequest("12345678"));

		assertThat(response.clientId()).startsWith("CLI-");
		assertThat(response.nombre()).isEqualTo("Ana Perez");
		assertThat(response.estado()).isEqualTo(EstadoCliente.ACTIVO);

		ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
		verify(eventPublisher).publishEvent(eventCaptor.capture());
		assertThat(eventCaptor.getValue()).isInstanceOfSatisfying(ClientRegisteredEvent.class, event -> {
			assertThat(event.clientId()).isEqualTo(response.clientId());
			assertThat(event.clientName()).isEqualTo("Ana Perez");
			assertThat(event.identification()).isEqualTo("12345678");
		});
	}

	@Test
	void desactivaClienteYPublicaEventoDeBaja() {
		Cliente cliente = cliente("CLI-1");
		when(clientRepository.findByClientId("CLI-1")).thenReturn(Optional.of(cliente));
		when(clientRepository.save(cliente)).thenReturn(cliente);

		clientService.deactivate("CLI-1");

		assertThat(cliente.getEstado()).isEqualTo(EstadoCliente.INACTIVO);

		ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
		verify(eventPublisher).publishEvent(eventCaptor.capture());
		assertThat(eventCaptor.getValue()).isInstanceOfSatisfying(ClientDeactivatedEvent.class,
				event -> assertThat(event.clientId()).isEqualTo("CLI-1"));
	}

	@Test
	void rechazaClienteInexistente() {
		when(clientRepository.findByClientId("CLI-404")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> clientService.findByClientId("CLI-404"))
			.isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
				assertThat(ex.getCode()).isEqualTo("CLIENTE_NO_ENCONTRADO");
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
			});
	}

	@Test
	void actualizaParcialmenteSoloLosCamposPresentes() {
		Cliente cliente = cliente("CLI-1");
		when(clientRepository.findByClientId("CLI-1")).thenReturn(Optional.of(cliente));
		when(clientRepository.save(cliente)).thenReturn(cliente);

		var response = clientService.updatePartially("CLI-1",
				new PatchClientRequest("Ana Actualizada", null, null, null, null, null));

		assertThat(response.nombre()).isEqualTo("Ana Actualizada");
		assertThat(response.identificacion()).isEqualTo("12345678");
		assertThat(response.telefono()).isEqualTo("3001234567");
	}

}
