package com.bolt.desafio.application.port.inbound

data class CustomerCommand(
    val name: String,
    val document: String,
    val address: AddressCommand,
    val consumerUnits: List<ConsumerUnitCommand>,
)

data class AddressCommand(
    val zipCode: String,
    val number: String,
    val complement: String?,
)

data class ConsumerUnitCommand(
    val name: String,
    val installationNumber: String,
    val address: AddressCommand,
)
