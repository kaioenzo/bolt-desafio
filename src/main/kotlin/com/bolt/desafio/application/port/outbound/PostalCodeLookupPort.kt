package com.bolt.desafio.application.port.outbound

import com.bolt.desafio.domain.model.Address

data class AddressLookupRequest(
    val zipCode: String,
    val number: String,
    val complement: String?,
)

interface PostalCodeLookupPort {
    fun resolve(request: AddressLookupRequest): Address
}
