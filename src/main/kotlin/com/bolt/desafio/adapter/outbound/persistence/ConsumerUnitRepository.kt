package com.bolt.desafio.adapter.outbound.persistence

import com.bolt.desafio.domain.model.ConsumerUnit
import org.springframework.data.jpa.repository.JpaRepository

interface ConsumerUnitRepository : JpaRepository<ConsumerUnit, Long> {
    fun existsByInstallationNumber(installationNumber: String): Boolean
    fun existsByInstallationNumberAndCustomerIdNot(installationNumber: String, customerId: Long): Boolean
}
