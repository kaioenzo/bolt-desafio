package com.bolt.desafio.adapter.outbound.persistence

import com.bolt.desafio.domain.model.AppUser
import org.springframework.data.jpa.repository.JpaRepository

interface AppUserRepository : JpaRepository<AppUser, Long> {
    fun findByEmailIgnoreCase(email: String): AppUser?
    fun existsByEmailIgnoreCase(email: String): Boolean
}
