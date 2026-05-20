package com.bolt.desafio.adapter.inbound.web

import com.bolt.desafio.application.port.inbound.CustomerManagementUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/customers")
@Tag(name = "Clientes", description = "Cadastro, manutenção e consulta de clientes")
class CustomerController(
    private val service: CustomerManagementUseCase,
) {
    @PostMapping
    @Operation(summary = "Cadastrar cliente")
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "Cliente criado"),
            ApiResponse(responseCode = "400", description = "Payload inválido"),
            ApiResponse(responseCode = "409", description = "Documento ou instalação duplicada"),
            ApiResponse(responseCode = "422", description = "Estado não atendido"),
        ],
    )
    fun create(@Valid @RequestBody request: CustomerRequest): ResponseEntity<CustomerResponse> {
        val response = CustomerResponse.from(service.create(request.toCommand()))
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar cliente")
    fun update(
        @Parameter(description = "ID do cliente") @PathVariable id: Long,
        @Valid @RequestBody request: CustomerRequest,
    ): CustomerResponse =
        CustomerResponse.from(service.update(id, request.toCommand()))

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remover cliente logicamente")
    fun delete(@Parameter(description = "ID do cliente") @PathVariable id: Long) {
        service.delete(id)
    }

    @GetMapping
    @Operation(summary = "Listar clientes ativos")
    fun listAll(): List<CustomerResponse> =
        service.listAll().map(CustomerResponse::from)

    @GetMapping("/{id}")
    @Operation(summary = "Buscar cliente pelo ID")
    fun findById(@Parameter(description = "ID do cliente") @PathVariable id: Long): CustomerResponse =
        CustomerResponse.from(service.findById(id))

    @GetMapping("/latest")
    @Operation(summary = "Listar os últimos clientes cadastrados")
    fun latest(
        @RequestParam(defaultValue = "20")
        @Parameter(description = "Limite entre 1 e 20")
        limit: Int,
    ): List<CustomerResponse> =
        service.latest(limit).map(CustomerResponse::from)
}
