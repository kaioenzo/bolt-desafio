package com.bolt.desafio.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "app_users")
class AppUser(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null,

    @Column(nullable = false, unique = true)
    open var email: String = "",

    @Column(name = "password_hash", nullable = false)
    open var passwordHash: String = "",

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    open var role: AppUserRole = AppUserRole.ADMIN,

    @Column(nullable = false)
    open var enabled: Boolean = true,

    @Column(nullable = false, updatable = false)
    open var createdAt: Instant = Instant.EPOCH,

    @Column(nullable = false)
    open var updatedAt: Instant = Instant.EPOCH,
) {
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
}

enum class AppUserRole {
    ADMIN,
}
