package com.bolt.desafio.application.port.outbound

data class CustomerAnalysisMessage(
    val topic: String = "analise_cliente_mg",
    val customerId: Long,
    val document: String,
    val consumerUnitInstallationNumbers: List<String>,
)

interface CustomerAnalysisPublisherPort {
    fun publish(message: CustomerAnalysisMessage)
}

data class InvalidCustomerAddressVerificationMessage(
    val topic: String = "endereco_cliente_invalido_verificacao",
    val customerId: Long,
    val document: String,
    val zipCodes: List<String>,
    val reason: String,
)

interface InvalidCustomerAddressVerificationPublisherPort {
    fun publish(message: InvalidCustomerAddressVerificationMessage)
}
