package com.bolt.desafio.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class Address(
    @Column(name = "zip_code", nullable = false, length = 8)
    var zipCode: String = "",

    @Column(name = "street", nullable = false)
    var street: String = "",

    @Column(name = "neighborhood", nullable = false)
    var neighborhood: String = "",

    @Column(name = "city", nullable = false)
    var city: String = "",

    @Column(name = "state", nullable = false, length = 2)
    var state: String = "",

    @Column(name = "number", nullable = false)
    var number: String = "",

    @Column(name = "complement")
    var complement: String? = null,
)
