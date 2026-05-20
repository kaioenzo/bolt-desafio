package com.bolt.desafio.domain.model

import com.bolt.desafio.domain.exception.DuplicateInstallationException
import com.bolt.desafio.domain.exception.UnsupportedStateException
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "customers")
open class Customer(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null,

    @Column(nullable = false)
    open var name: String = "",

    @Column(nullable = false, unique = true)
    open var document: String = "",

    @Embedded
    open var address: Address = Address(),

    @OneToMany(mappedBy = "customer", cascade = [CascadeType.ALL], orphanRemoval = true)
    open var consumerUnits: MutableList<ConsumerUnit> = mutableListOf(),

    @Column(nullable = false)
    open var active: Boolean = true,

    @Column(nullable = false)
    open var addressVerified: Boolean = true,

    @Column(nullable = false)
    open var addressVerificationProcessed: Boolean = true,

    @Column(nullable = false, updatable = false)
    open var createdAt: Instant = Instant.EPOCH,

    @Column(nullable = false)
    open var updatedAt: Instant = Instant.EPOCH,
) {
    fun updateRegistration(
        name: String,
        document: String,
        address: Address,
        consumerUnits: List<ConsumerUnit>,
    ) {
        this.name = name.trim()
        this.document = document
        this.address = address
        replaceConsumerUnits(consumerUnits)
        validateConsumerUnits()
    }

    fun markAddressVerificationPending() {
        addressVerified = false
        addressVerificationProcessed = false
    }

    fun markAddressVerificationValid(
        address: Address,
        consumerUnitAddresses: Map<String, Address>,
    ) {
        this.address = address
        consumerUnits.forEach { unit ->
            consumerUnitAddresses[unit.installationNumber]?.let { unit.address = it }
        }
        validateConsumerUnits()
        addressVerified = true
        addressVerificationProcessed = true
    }

    fun markAddressVerificationInvalid() {
        addressVerified = false
        addressVerificationProcessed = true
    }

    fun requiresCustomerAnalysis(): Boolean =
        addressVerified && consumerUnits.any { it.isInState(MINAS_GERAIS) }

    private fun replaceConsumerUnits(units: List<ConsumerUnit>) {
        val existingByInstallation = consumerUnits.associateBy { it.installationNumber }
        val incomingInstallations = units.map { it.installationNumber }.toSet()

        consumerUnits.removeAll { it.installationNumber !in incomingInstallations }

        units.forEach { incoming ->
            val existing = existingByInstallation[incoming.installationNumber]
            if (existing != null) {
                existing.name = incoming.name
                existing.address = incoming.address
            } else {
                incoming.customer = this
                consumerUnits.add(incoming)
            }
        }
    }

    fun deactivate() {
        active = false
    }

    private fun validateConsumerUnits() {
        val repeatedInstallation = consumerUnits.map { it.installationNumber }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .firstOrNull()

        if (repeatedInstallation != null) {
            throw DuplicateInstallationException(repeatedInstallation)
        }

        consumerUnits.firstOrNull { it.isInAnyState(UNSUPPORTED_CONSUMER_UNIT_STATES) }
            ?.let { throw UnsupportedStateException(it.address.state.uppercase()) }
    }

    @PrePersist
    fun onCreate() {
        val now = Instant.now()
        createdAt = now
        updatedAt = now
    }

    @PreUpdate
    fun onUpdate() {
        updatedAt = Instant.now()
    }

    companion object {
        private const val MINAS_GERAIS = "MG"
        var UNSUPPORTED_CONSUMER_UNIT_STATES = setOf("SP", "RS", "PR")

        fun register(
            name: String,
            document: String,
            address: Address,
            consumerUnits: List<ConsumerUnit>,
        ): Customer =
            Customer().apply {
                updateRegistration(
                    name = name,
                    document = document,
                    address = address,
                    consumerUnits = consumerUnits,
                )
            }

        fun registerPendingAddressVerification(
            name: String,
            document: String,
            address: Address,
            consumerUnits: List<ConsumerUnit>,
        ): Customer =
            register(
                name = name,
                document = document,
                address = address,
                consumerUnits = consumerUnits,
            ).apply {
                markAddressVerificationPending()
            }
    }
}
