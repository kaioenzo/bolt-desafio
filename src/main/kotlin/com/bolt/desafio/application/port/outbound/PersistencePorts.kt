package com.bolt.desafio.application.port.outbound

import com.bolt.desafio.domain.model.Customer

interface CustomerPersistencePort {
    fun existsByDocument(document: String): Boolean
    fun existsByDocumentAndIdNot(document: String, id: Long): Boolean
    fun save(customer: Customer): Customer
    fun saveAndFlush(customer: Customer): Customer
    fun findActiveById(id: Long): Customer?
    fun findAllActive(): List<Customer>
    fun findLatestActive(limit: Int): List<Customer>
    fun findPendingAddressVerification(limit: Int): List<Customer>
}

interface ConsumerUnitPersistencePort {
    fun existsByInstallationNumber(installationNumber: String): Boolean
    fun existsByInstallationNumberAndCustomerIdNot(installationNumber: String, customerId: Long): Boolean
}
