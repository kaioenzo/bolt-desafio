package com.bolt.desafio.adapter.outbound.messaging

import com.bolt.desafio.application.port.outbound.CustomerAnalysisMessage
import com.bolt.desafio.application.port.outbound.InvalidCustomerAddressVerificationMessage

data class CustomerAnalysisRequestedEvent(
    val message: CustomerAnalysisMessage,
)

data class InvalidCustomerAddressVerificationEvent(
    val message: InvalidCustomerAddressVerificationMessage,
)
