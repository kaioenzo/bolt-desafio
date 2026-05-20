package com.bolt.desafio.config

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient

@Configuration
class HttpConfig {
    @Bean
    @ConditionalOnMissingBean(RestClient.Builder::class)
    fun restClientBuilder(): RestClient.Builder = RestClient.builder()

    @Bean
    fun viaCepRestClient(builder: RestClient.Builder, properties: ViaCepProperties): RestClient {
        val requestFactory = SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(properties.timeoutMs.toInt())
            setReadTimeout(properties.timeoutMs.toInt())
        }
        return builder
            .baseUrl(properties.baseUrl.trimEnd('/'))
            .requestFactory(requestFactory)
            .build()
    }
}
