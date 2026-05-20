package com.bolt.desafio.application.service

import com.bolt.desafio.application.port.inbound.AddressCommand
import com.bolt.desafio.application.port.outbound.AddressLookupRequest
import com.bolt.desafio.application.port.outbound.PostalCodeLookupPort
import com.bolt.desafio.domain.model.Address
import org.springframework.stereotype.Component

@Component
class AddressResolver(
    private val postalCodeLookupPort: PostalCodeLookupPort,
) {
    fun resolve(command: AddressCommand): Address =
        postalCodeLookupPort.resolve(
            AddressLookupRequest(
                zipCode = command.zipCode,
                number = command.number,
                complement = command.complement,
            ),
        )

    fun unresolved(command: AddressCommand): Address =
        Address(
            zipCode = command.zipCode.onlyDigits(),
            number = command.number,
            complement = command.complement,
        )
}

private fun String.onlyDigits(): String = filter(Char::isDigit)
