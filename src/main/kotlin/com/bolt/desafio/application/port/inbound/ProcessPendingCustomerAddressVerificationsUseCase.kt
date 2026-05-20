package com.bolt.desafio.application.port.inbound

interface ProcessPendingCustomerAddressVerificationsUseCase {
    fun processPending(limit: Int)
}
