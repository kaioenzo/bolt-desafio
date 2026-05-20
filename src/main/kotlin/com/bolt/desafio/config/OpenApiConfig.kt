package com.bolt.desafio.config

import io.swagger.v3.oas.annotations.OpenAPIDefinition
import io.swagger.v3.oas.annotations.info.Info
import org.springframework.context.annotation.Configuration

@Configuration
@OpenAPIDefinition(
    info = Info(
        title = "Desafio Clientes API",
        version = "v1",
        description = "API de cadastro de clientes com ViaCEP, resiliência, verificação assíncrona de endereço e evento lógico para análise de clientes de MG.",
    ),
)
class OpenApiConfig
