package com.bolt.desafio.application.port.inbound

interface CustomerManagementUseCase {
    fun create(command: CustomerCommand): CustomerView
    fun update(id: Long, command: CustomerCommand): CustomerView
    fun delete(id: Long)
    fun listAll(): List<CustomerView>
    fun findById(id: Long): CustomerView
    fun latest(limit: Int): List<CustomerView>
}
