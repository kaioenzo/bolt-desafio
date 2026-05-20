package com.bolt.desafio.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "consumer_units")
open class ConsumerUnit(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null,

    @Column(nullable = false)
    open var name: String = "",

    @Column(nullable = false, unique = true)
    open var installationNumber: String = "",

    @Embedded
    open var address: Address = Address(),

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    open var customer: Customer? = null,
) {
    fun isInState(state: String): Boolean = address.state.equals(state, ignoreCase = true)

    fun isInAnyState(states: Set<String>): Boolean = address.state.uppercase() in states
}
