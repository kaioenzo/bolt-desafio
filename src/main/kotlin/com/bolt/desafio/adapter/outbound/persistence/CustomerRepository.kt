package com.bolt.desafio.adapter.outbound.persistence

import com.bolt.desafio.domain.model.Customer
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

interface CustomerRepository : JpaRepository<Customer, Long> {
    fun existsByDocument(document: String): Boolean
    fun existsByDocumentAndIdNot(document: String, id: Long): Boolean

    @EntityGraph(attributePaths = ["consumerUnits"])
    fun findByActiveTrue(pageable: Pageable): List<Customer>

    @EntityGraph(attributePaths = ["consumerUnits"])
    fun findByIdAndActiveTrue(id: Long): Customer?

    fun findByActiveTrueOrderByCreatedAtDesc(pageable: Pageable): List<Customer>

    fun findByActiveTrueAndAddressVerifiedFalseAndAddressVerificationProcessedFalseOrderByCreatedAtAsc(
        pageable: Pageable,
    ): List<Customer>
}
