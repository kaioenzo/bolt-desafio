package com.bolt.desafio.application.service

import com.bolt.desafio.domain.model.ConsumerUnit
import com.bolt.desafio.domain.model.Customer
import com.bolt.desafio.domain.exception.CustomerNotFoundException
import com.bolt.desafio.domain.exception.DuplicateDocumentException
import com.bolt.desafio.domain.exception.DuplicateInstallationException
import com.bolt.desafio.application.port.inbound.CustomerCommand
import com.bolt.desafio.application.port.inbound.CustomerManagementUseCase
import com.bolt.desafio.application.port.inbound.CustomerView
import com.bolt.desafio.application.port.inbound.ConsumerUnitCommand
import com.bolt.desafio.application.port.outbound.ConsumerUnitPersistencePort
import com.bolt.desafio.application.port.outbound.CustomerAnalysisMessage
import com.bolt.desafio.application.port.outbound.CustomerAnalysisPublisherPort
import com.bolt.desafio.application.port.outbound.CustomerPersistencePort
import com.bolt.desafio.domain.exception.PostalCodeUnavailableException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

@Service
class CustomerApplicationService(
    private val customerPersistencePort: CustomerPersistencePort,
    private val consumerUnitPersistencePort: ConsumerUnitPersistencePort,
    private val addressResolver: AddressResolver,
    private val customerAnalysisPublisher: CustomerAnalysisPublisherPort,
) : CustomerManagementUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun create(command: CustomerCommand): CustomerView {
        val normalizedDocument = command.document.onlyDigits()
        ensureUniqueDocument(normalizedDocument)
        ensureUniqueInstallationsForCreate(command.consumerUnits)

        val customer = try {
            Customer.register(
                name = command.name,
                document = normalizedDocument,
                address = addressResolver.resolve(command.address),
                consumerUnits = buildConsumerUnits(command.consumerUnits, resolveAddress = true),
            )
        } catch (ex: PostalCodeUnavailableException) {
            logger.warn("ViaCEP indisponível no cadastro; cliente será criado com endereço pendente")
            Customer.registerPendingAddressVerification(
                name = command.name,
                document = normalizedDocument,
                address = addressResolver.unresolved(command.address),
                consumerUnits = buildConsumerUnits(command.consumerUnits, resolveAddress = false),
            )
        }

        val saved = customerPersistencePort.saveAndFlush(customer)
        if (saved.requiresCustomerAnalysis()) {
            publishAfterCommit(saved.toAnalysisMessage())
        }
        logger.info("Cliente criado customerId={} consumerUnits={}", saved.id, saved.consumerUnits.size)

        return CustomerView.from(saved)
    }

    @Transactional
    override fun update(id: Long, command: CustomerCommand): CustomerView {
        val customer = customerPersistencePort.findActiveById(id) ?: throw CustomerNotFoundException(id)
        val normalizedDocument = command.document.onlyDigits()
        ensureUniqueDocumentForUpdate(normalizedDocument, id)
        ensureUniqueInstallationsForUpdate(command.consumerUnits, id)

        customer.updateRegistration(
            name = command.name,
            document = normalizedDocument,
            address = addressResolver.resolve(command.address),
            consumerUnits = buildConsumerUnits(command.consumerUnits, resolveAddress = true),
        )

        val saved = customerPersistencePort.saveAndFlush(customer)
        logger.info("Cliente atualizado customerId={} consumerUnits={}", saved.id, saved.consumerUnits.size)
        return CustomerView.from(saved)
    }

    @Transactional
    override fun delete(id: Long) {
        val customer = customerPersistencePort.findActiveById(id) ?: throw CustomerNotFoundException(id)
        customer.deactivate()
        customerPersistencePort.save(customer)
        logger.info("Cliente removido logicamente customerId={}", id)
    }

    @Transactional(readOnly = true)
    override fun listAll(): List<CustomerView> =
        customerPersistencePort.findAllActive().map(CustomerView::from)

    @Transactional(readOnly = true)
    override fun findById(id: Long): CustomerView =
        CustomerView.from(customerPersistencePort.findActiveById(id) ?: throw CustomerNotFoundException(id))

    @Transactional(readOnly = true)
    override fun latest(limit: Int): List<CustomerView> {
        val safeLimit = limit.coerceIn(1, 20)
        return customerPersistencePort.findLatestActive(safeLimit)
            .map(CustomerView::from)
    }

    private fun ensureUniqueDocument(document: String) {
        if (customerPersistencePort.existsByDocument(document)) {
            throw DuplicateDocumentException(document)
        }
    }

    private fun ensureUniqueDocumentForUpdate(document: String, customerId: Long) {
        if (customerPersistencePort.existsByDocumentAndIdNot(document, customerId)) {
            throw DuplicateDocumentException(document)
        }
    }

    private fun ensureUniqueInstallationsForCreate(units: List<ConsumerUnitCommand>) {
        units.forEach {
            val installationNumber = it.installationNumber.trim()
            if (consumerUnitPersistencePort.existsByInstallationNumber(installationNumber)) {
                throw DuplicateInstallationException(installationNumber)
            }
        }
    }

    private fun ensureUniqueInstallationsForUpdate(units: List<ConsumerUnitCommand>, customerId: Long) {
        units.forEach {
            val installationNumber = it.installationNumber.trim()
            if (consumerUnitPersistencePort.existsByInstallationNumberAndCustomerIdNot(installationNumber, customerId)) {
                throw DuplicateInstallationException(installationNumber)
            }
        }
    }

    private fun buildConsumerUnits(
        commands: List<ConsumerUnitCommand>,
        resolveAddress: Boolean,
    ): List<ConsumerUnit> =
        commands.map { command ->
            ConsumerUnit(
                name = command.name.trim(),
                installationNumber = command.installationNumber.trim(),
                address = if (resolveAddress) {
                    addressResolver.resolve(command.address)
                } else {
                    addressResolver.unresolved(command.address)
                },
            )
        }

    private fun publishAfterCommit(message: CustomerAnalysisMessage) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            customerAnalysisPublisher.publish(message)
            return
        }

        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() {
                    customerAnalysisPublisher.publish(message)
                }
            },
        )
    }

    private fun Customer.toAnalysisMessage(): CustomerAnalysisMessage =
        CustomerAnalysisMessage(
            customerId = requireNotNull(id),
            document = document,
            consumerUnitInstallationNumbers = consumerUnits.map { it.installationNumber },
        )
}

private fun String.onlyDigits(): String = filter(Char::isDigit)
