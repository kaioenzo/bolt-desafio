package com.bolt.desafio.application.service

import com.bolt.desafio.application.port.inbound.ProcessPendingCustomerAddressVerificationsUseCase
import com.bolt.desafio.application.port.outbound.AddressLookupRequest
import com.bolt.desafio.application.port.outbound.CustomerAnalysisMessage
import com.bolt.desafio.application.port.outbound.CustomerAnalysisPublisherPort
import com.bolt.desafio.application.port.outbound.CustomerPersistencePort
import com.bolt.desafio.application.port.outbound.InvalidCustomerAddressVerificationMessage
import com.bolt.desafio.application.port.outbound.InvalidCustomerAddressVerificationPublisherPort
import com.bolt.desafio.application.port.outbound.PostalCodeLookupPort
import com.bolt.desafio.domain.exception.PostalCodeNotFoundException
import com.bolt.desafio.domain.exception.PostalCodeUnavailableException
import com.bolt.desafio.domain.model.Address
import com.bolt.desafio.domain.model.Customer
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

@Service
class CustomerAddressVerificationApplicationService(
    private val customerPersistencePort: CustomerPersistencePort,
    private val postalCodeLookupPort: PostalCodeLookupPort,
    private val customerAnalysisPublisher: CustomerAnalysisPublisherPort,
    private val invalidAddressPublisher: InvalidCustomerAddressVerificationPublisherPort,
) : ProcessPendingCustomerAddressVerificationsUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun processPending(limit: Int) {
        val pendingCustomers = customerPersistencePort.findPendingAddressVerification(limit)
        if (pendingCustomers.isEmpty()) {
            return
        }

        logger.info("Processando verificações pendentes de endereço count={}", pendingCustomers.size)
        pendingCustomers.forEach(::processCustomer)
    }

    private fun processCustomer(customer: Customer) {
        try {
            val verifiedCustomerAddress = postalCodeLookupPort.resolve(customer.address.toLookupRequest())
            val verifiedConsumerUnitAddresses = customer.consumerUnits.associate { unit ->
                unit.installationNumber to postalCodeLookupPort.resolve(unit.address.toLookupRequest())
            }
            val blockedState = verifiedConsumerUnitAddresses.values
                .firstOrNull { it.state.uppercase() in Customer.UNSUPPORTED_CONSUMER_UNIT_STATES }
                ?.state

            if (blockedState != null) {
                markInvalid(customer, "Unidade consumidora em estado não atendido: $blockedState")
                return
            }

            customer.markAddressVerificationValid(
                address = verifiedCustomerAddress,
                consumerUnitAddresses = verifiedConsumerUnitAddresses,
            )
            customerPersistencePort.save(customer)
            if (customer.requiresCustomerAnalysis()) {
                publishAfterCommit(customer.toAnalysisMessage())
            }
            logger.info("Endereço pendente validado customerId={}", customer.id)
        } catch (ex: PostalCodeUnavailableException) {
            logger.warn("ViaCEP segue indisponível para verificação assíncrona customerId={}", customer.id)
        } catch (ex: PostalCodeNotFoundException) {
            markInvalid(customer, ex.message.orEmpty())
        }
    }

    private fun markInvalid(customer: Customer, reason: String) {
        customer.markAddressVerificationInvalid()
        customerPersistencePort.save(customer)
        publishAfterCommit(customer.toInvalidAddressMessage(reason))
        logger.info("Endereço pendente marcado como inválido customerId={} reason={}", customer.id, reason)
    }

    private fun Address.toLookupRequest(): AddressLookupRequest =
        AddressLookupRequest(
            zipCode = zipCode,
            number = number,
            complement = complement,
        )

    private fun Customer.toAnalysisMessage(): CustomerAnalysisMessage =
        CustomerAnalysisMessage(
            customerId = requireNotNull(id),
            document = document,
            consumerUnitInstallationNumbers = consumerUnits.map { it.installationNumber },
        )

    private fun Customer.toInvalidAddressMessage(reason: String): InvalidCustomerAddressVerificationMessage =
        InvalidCustomerAddressVerificationMessage(
            customerId = requireNotNull(id),
            document = document,
            zipCodes = (listOf(address.zipCode) + consumerUnits.map { it.address.zipCode }).distinct(),
            reason = reason,
        )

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

    private fun publishAfterCommit(message: InvalidCustomerAddressVerificationMessage) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            invalidAddressPublisher.publish(message)
            return
        }

        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() {
                    invalidAddressPublisher.publish(message)
                }
            },
        )
    }
}
