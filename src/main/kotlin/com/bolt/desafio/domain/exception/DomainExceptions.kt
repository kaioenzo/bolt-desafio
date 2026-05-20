package com.bolt.desafio.domain.exception

sealed class DomainException(message: String) : RuntimeException(message)

class CustomerNotFoundException(id: Long) : DomainException("Cliente $id não encontrado")

class DuplicateDocumentException(document: String) :
    DomainException("Já existe cliente cadastrado com o documento $document")

class DuplicateInstallationException(installationNumber: String) :
    DomainException("A unidade consumidora $installationNumber já está vinculada a outro cliente")

class UnsupportedStateException(state: String) :
    DomainException("Não atendemos unidades consumidoras no estado $state")

class PostalCodeNotFoundException(zipCode: String) :
    DomainException("CEP $zipCode não encontrado")

class PostalCodeUnavailableException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)
