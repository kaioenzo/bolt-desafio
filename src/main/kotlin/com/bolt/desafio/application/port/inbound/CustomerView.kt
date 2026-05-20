package com.bolt.desafio.application.port.inbound

import com.bolt.desafio.domain.model.Address
import com.bolt.desafio.domain.model.ConsumerUnit
import com.bolt.desafio.domain.model.Customer
import java.time.Instant

data class CustomerView(
    val id: Long,
    val name: String,
    val document: String,
    val address: AddressView,
    val consumerUnits: List<ConsumerUnitView>,
    val active: Boolean,
    val addressVerified: Boolean,
    val addressVerificationProcessed: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(customer: Customer): CustomerView =
            CustomerView(
                id = requireNotNull(customer.id),
                name = customer.name,
                document = customer.document,
                address = AddressView.from(customer.address),
                consumerUnits = customer.consumerUnits.map(ConsumerUnitView::from),
                active = customer.active,
                addressVerified = customer.addressVerified,
                addressVerificationProcessed = customer.addressVerificationProcessed,
                createdAt = customer.createdAt,
                updatedAt = customer.updatedAt,
            )
    }
}

data class AddressView(
    val zipCode: String,
    val street: String,
    val neighborhood: String,
    val city: String,
    val state: String,
    val number: String,
    val complement: String?,
) {
    companion object {
        fun from(address: Address): AddressView =
            AddressView(
                zipCode = address.zipCode,
                street = address.street,
                neighborhood = address.neighborhood,
                city = address.city,
                state = address.state,
                number = address.number,
                complement = address.complement,
            )
    }
}

data class ConsumerUnitView(
    val id: Long,
    val name: String,
    val installationNumber: String,
    val address: AddressView,
) {
    companion object {
        fun from(unit: ConsumerUnit): ConsumerUnitView =
            ConsumerUnitView(
                id = requireNotNull(unit.id),
                name = unit.name,
                installationNumber = unit.installationNumber,
                address = AddressView.from(unit.address),
            )
    }
}
