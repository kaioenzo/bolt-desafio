package com.bolt.desafio.adapter.inbound.web

import com.bolt.desafio.application.port.inbound.AddressCommand
import com.bolt.desafio.application.port.inbound.AddressView
import com.bolt.desafio.application.port.inbound.ConsumerUnitCommand
import com.bolt.desafio.application.port.inbound.ConsumerUnitView
import com.bolt.desafio.application.port.inbound.CustomerCommand
import com.bolt.desafio.application.port.inbound.CustomerView
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant

@Schema(description = "Payload para criar ou atualizar um cliente")
data class CustomerRequest(
    @field:NotBlank
    @field:Size(max = 120)
    @Schema(example = "Maria Silva")
    val name: String,

    @field:NotBlank
    @field:Size(min = 11, max = 18)
    @Schema(example = "12345678901", description = "CPF/CNPJ. A pontuação é removida antes de persistir.")
    val document: String,

    @field:Valid
    val address: AddressRequest,

    @field:Valid
    @field:NotEmpty
    val consumerUnits: List<ConsumerUnitRequest>,
) {
    fun toCommand(): CustomerCommand =
        CustomerCommand(
            name = name,
            document = document,
            address = address.toCommand(),
            consumerUnits = consumerUnits.map(ConsumerUnitRequest::toCommand),
        )
}

@Schema(description = "Endereço informado pelo consumidor. Rua, bairro, cidade e UF são resolvidos pelo ViaCEP.")
data class AddressRequest(
    @field:NotBlank
    @field:Pattern(regexp = "\\d{5}-?\\d{3}", message = "CEP deve conter 8 dígitos")
    @Schema(example = "30130-010")
    val zipCode: String,

    @field:NotBlank
    @field:Size(max = 20)
    @Schema(example = "100")
    val number: String,

    @field:Size(max = 80)
    @Schema(example = "Apto 301")
    val complement: String? = null,
) {
    fun toCommand(): AddressCommand =
        AddressCommand(
            zipCode = zipCode,
            number = number,
            complement = complement,
        )
}

@Schema(description = "Unidade consumidora vinculada ao cliente")
data class ConsumerUnitRequest(
    @field:NotBlank
    @field:Size(max = 100)
    @Schema(example = "Minha casa")
    val name: String,

    @field:NotBlank
    @field:Size(max = 60)
    @Schema(example = "INST-0001")
    val installationNumber: String,

    @field:Valid
    val address: AddressRequest,
) {
    fun toCommand(): ConsumerUnitCommand =
        ConsumerUnitCommand(
            name = name,
            installationNumber = installationNumber,
            address = address.toCommand(),
        )
}

@Schema(description = "Cliente retornado pela API")
data class CustomerResponse(
    val id: Long,
    val name: String,
    val document: String,
    val address: AddressResponse,
    val consumerUnits: List<ConsumerUnitResponse>,
    val active: Boolean,
    @Schema(description = "Indica se todos os endereços do cliente foram verificados pelo ViaCEP.")
    val addressVerified: Boolean,

    @Schema(description = "Indica se a verificação assíncrona de endereço já foi concluída.")
    val addressVerificationProcessed: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(view: CustomerView): CustomerResponse =
            CustomerResponse(
                id = view.id,
                name = view.name,
                document = view.document,
                address = AddressResponse.from(view.address),
                consumerUnits = view.consumerUnits.map(ConsumerUnitResponse::from),
                active = view.active,
                addressVerified = view.addressVerified,
                addressVerificationProcessed = view.addressVerificationProcessed,
                createdAt = view.createdAt,
                updatedAt = view.updatedAt,
            )
    }
}

data class AddressResponse(
    val zipCode: String,
    val street: String,
    val neighborhood: String,
    val city: String,
    val state: String,
    val number: String,
    val complement: String?,
) {
    companion object {
        fun from(view: AddressView): AddressResponse =
            AddressResponse(
                zipCode = view.zipCode,
                street = view.street,
                neighborhood = view.neighborhood,
                city = view.city,
                state = view.state,
                number = view.number,
                complement = view.complement,
            )
    }
}

data class ConsumerUnitResponse(
    val id: Long,
    val name: String,
    val installationNumber: String,
    val address: AddressResponse,
) {
    companion object {
        fun from(view: ConsumerUnitView): ConsumerUnitResponse =
            ConsumerUnitResponse(
                id = view.id,
                name = view.name,
                installationNumber = view.installationNumber,
                address = AddressResponse.from(view.address),
            )
    }
}
