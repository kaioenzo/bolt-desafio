package com.bolt.desafio.adapter.outbound.persistence

import com.bolt.desafio.application.port.outbound.ConsumerUnitPersistencePort
import com.bolt.desafio.application.port.outbound.CustomerPersistencePort
import com.bolt.desafio.domain.model.Customer
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component

@Component
class JpaCustomerPersistenceAdapter(
    private val customerRepository: CustomerRepository,
) : CustomerPersistencePort {
    override fun existsByDocument(document: String): Boolean =
        customerRepository.existsByDocument(document)

    override fun existsByDocumentAndIdNot(document: String, id: Long): Boolean =
        customerRepository.existsByDocumentAndIdNot(document, id)

    override fun save(customer: Customer): Customer =
        customerRepository.save(customer)

    override fun saveAndFlush(customer: Customer): Customer =
        customerRepository.saveAndFlush(customer)

    override fun findActiveById(id: Long): Customer? =
        customerRepository.findByIdAndActiveTrue(id)

    override fun findAllActive(): List<Customer> =
        customerRepository.findByActiveTrue(Pageable.unpaged())

    override fun findLatestActive(limit: Int): List<Customer> =
        customerRepository.findByActiveTrueOrderByCreatedAtDesc(PageRequest.of(0, limit))

    override fun findPendingAddressVerification(limit: Int): List<Customer> =
        customerRepository.findByActiveTrueAndAddressVerifiedFalseAndAddressVerificationProcessedFalseOrderByCreatedAtAsc(
            PageRequest.of(0, limit.coerceAtLeast(1)),
        )
}

@Component
class JpaConsumerUnitPersistenceAdapter(
    private val consumerUnitRepository: ConsumerUnitRepository,
) : ConsumerUnitPersistencePort {
    override fun existsByInstallationNumber(installationNumber: String): Boolean =
        consumerUnitRepository.existsByInstallationNumber(installationNumber)

    override fun existsByInstallationNumberAndCustomerIdNot(installationNumber: String, customerId: Long): Boolean =
        consumerUnitRepository.existsByInstallationNumberAndCustomerIdNot(installationNumber, customerId)
}
