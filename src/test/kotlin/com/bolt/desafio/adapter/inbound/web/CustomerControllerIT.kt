package com.bolt.desafio.adapter.inbound.web

import com.bolt.desafio.domain.model.Address
import com.bolt.desafio.domain.exception.PostalCodeNotFoundException
import com.bolt.desafio.domain.exception.PostalCodeUnavailableException
import com.bolt.desafio.application.port.inbound.ProcessPendingCustomerAddressVerificationsUseCase
import com.bolt.desafio.application.port.outbound.AddressLookupRequest
import com.bolt.desafio.application.port.outbound.PostalCodeLookupPort
import com.bolt.desafio.adapter.outbound.messaging.InvalidCustomerAddressVerificationEvent
import com.bolt.desafio.adapter.outbound.messaging.CustomerAnalysisRequestedEvent
import com.bolt.desafio.adapter.outbound.persistence.ConsumerUnitRepository
import com.bolt.desafio.adapter.outbound.persistence.CustomerRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.context.event.EventListener
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.concurrent.CopyOnWriteArrayList

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerControllerIT {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var customerRepository: CustomerRepository

    @Autowired
    private lateinit var consumerUnitRepository: ConsumerUnitRepository

    @Autowired
    private lateinit var eventRecorder: CustomerAnalysisEventRecorder

    @Autowired
    private lateinit var invalidAddressEventRecorder: InvalidCustomerAddressVerificationEventRecorder

    @Autowired
    private lateinit var fakePostalCodeLookupPort: FakePostalCodeLookupPort

    @Autowired
    private lateinit var processPendingAddressVerificationsUseCase: ProcessPendingCustomerAddressVerificationsUseCase

    @BeforeEach
    fun setUp() {
        consumerUnitRepository.deleteAll()
        customerRepository.deleteAll()
        eventRecorder.events.clear()
        invalidAddressEventRecorder.events.clear()
        fakePostalCodeLookupPort.reset()
    }

    @Test
    fun shouldReturnUnauthorized_whenCustomerEndpointIsAccessedWithoutAuthentication() {
        mockMvc.perform(get("/api/v1/customers"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun shouldCreateCustomer_whenAuthenticatedMutatingRequestDoesNotHaveCsrfToken() {
        mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customerPayload(document = "12345678900"))),
        )
            .andExpect(status().isCreated)
    }

    @Test
    fun shouldLoginAndReturnAuthenticatedUser_whenCredentialsAreValid() {
        val result = mockMvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf("email" to "admin@desafio.local", "password" to "admin123"),
                    ),
                ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.email").value("admin@desafio.local"))
            .andExpect(jsonPath("$.authorities[0]").value("ROLE_ADMIN"))
            .andReturn()

        val session = result.request.session as MockHttpSession
        mockMvc.perform(get("/api/v1/auth/me").session(session))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.email").value("admin@desafio.local"))
    }

    @Test
    fun shouldReturnUnauthorized_whenLoginCredentialsAreInvalid() {
        mockMvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf("email" to "admin@desafio.local", "password" to "wrong-password"),
                    ),
                ),
        )
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun shouldLogoutAndInvalidateSession_whenAuthenticated() {
        val loginResult = mockMvc.perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        mapOf("email" to "admin@desafio.local", "password" to "admin123"),
                    ),
                ),
        )
            .andExpect(status().isOk)
            .andReturn()

        val session = loginResult.request.session as MockHttpSession
        mockMvc.perform(post("/api/v1/auth/logout").session(session))
            .andExpect(status().isNoContent)

        mockMvc.perform(get("/api/v1/auth/me").session(session))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun shouldCreateCustomerAndPublishMgEvent_whenConsumerUnitIsInMinasGerais() {
        mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customerPayload(document = "12345678901"))),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.addressVerified").value(true))
            .andExpect(jsonPath("$.addressVerificationProcessed").value(true))
            .andExpect(jsonPath("$.address.state").value("MG"))
            .andExpect(jsonPath("$.consumerUnits[0].address.state").value("MG"))

        assertThat(customerRepository.count()).isEqualTo(1)
        assertThat(eventRecorder.events).hasSize(1)
        assertThat(eventRecorder.events.first().message.topic).isEqualTo("analise_cliente_mg")
    }

    @Test
    fun shouldReturnConflict_whenDocumentAlreadyExists() {
        createCustomer(document = "12345678901", installationNumber = "INST-1")

        mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        customerPayload(document = "12345678901", installationNumber = "INST-2"),
                    ),
                ),
        )
            .andExpect(status().isConflict)
    }

    @Test
    fun shouldRejectCustomer_whenConsumerUnitIsInUnsupportedState() {
        mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        customerPayload(
                            document = "12345678902",
                            unitZipCode = "01001000",
                            installationNumber = "INST-SP",
                        ),
                    ),
                ),
        )
            .andExpect(status().isUnprocessableEntity)

        assertThat(customerRepository.count()).isZero()
    }

    @Test
    fun shouldCreatePendingCustomer_whenViaCepIsUnavailable() {
        mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        customerPayload(
                            document = "12345678903",
                            customerZipCode = "99999999",
                            installationNumber = "INST-VIACEP",
                        ),
                    ),
                ),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.addressVerified").value(false))
            .andExpect(jsonPath("$.addressVerificationProcessed").value(false))

        val customer = customerRepository.findAll().single()
        assertThat(customer.addressVerified).isFalse()
        assertThat(customer.addressVerificationProcessed).isFalse()
        assertThat(eventRecorder.events).isEmpty()
    }

    @Test
    fun shouldFailWithNotFound_whenViaCepDoesNotKnowZipCode() {
        fakePostalCodeLookupPort.unavailableZipCodes.clear()
        fakePostalCodeLookupPort.notFoundZipCodes.add("99999999")

        mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        customerPayload(
                            document = "12345678908",
                            customerZipCode = "99999999",
                            installationNumber = "INST-NF",
                        ),
                    ),
                ),
        )
            .andExpect(status().isNotFound)

        assertThat(customerRepository.count()).isZero()
    }

    @Test
    fun shouldUpdateCustomer_whenSameInstallationNumberIsKept() {
        val id = createCustomer(document = "12345678910", installationNumber = "INST-KEEP")

        mockMvc.perform(
            put("/api/v1/customers/{id}", id)
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        customerPayload(
                            document = "12345678910",
                            installationNumber = "INST-KEEP",
                        ).toMutableMap().apply { put("name", "Maria Atualizada") },
                    ),
                ),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Maria Atualizada"))
            .andExpect(jsonPath("$.consumerUnits[0].installationNumber").value("INST-KEEP"))
    }

    @Test
    fun shouldVerifyPendingCustomerAddress_whenViaCepIsAvailableAgain() {
        val id = createCustomer(
            document = "12345678911",
            installationNumber = "INST-PENDING-OK",
            customerZipCode = "99999999",
        )
        eventRecorder.events.clear()
        fakePostalCodeLookupPort.unavailableZipCodes.clear()
        fakePostalCodeLookupPort.statesByZipCode["99999999"] = "MG"

        processPendingAddressVerificationsUseCase.processPending(10)

        val customer = customerRepository.findById(id).orElseThrow()
        assertThat(customer.addressVerified).isTrue()
        assertThat(customer.addressVerificationProcessed).isTrue()
        assertThat(customer.address.state).isEqualTo("MG")
        assertThat(eventRecorder.events).hasSize(1)
        assertThat(eventRecorder.events.first().message.topic).isEqualTo("analise_cliente_mg")
        assertThat(invalidAddressEventRecorder.events).isEmpty()
    }

    @Test
    fun shouldMarkPendingCustomerAddressAsInvalid_whenViaCepDoesNotKnowZipCode() {
        val id = createCustomer(
            document = "12345678912",
            installationNumber = "INST-PENDING-NF",
            customerZipCode = "99999999",
        )
        fakePostalCodeLookupPort.unavailableZipCodes.clear()
        fakePostalCodeLookupPort.notFoundZipCodes.add("99999999")

        processPendingAddressVerificationsUseCase.processPending(10)
        processPendingAddressVerificationsUseCase.processPending(10)

        val customer = customerRepository.findById(id).orElseThrow()
        assertThat(customer.addressVerified).isFalse()
        assertThat(customer.addressVerificationProcessed).isTrue()
        assertThat(invalidAddressEventRecorder.events).hasSize(1)
        assertThat(invalidAddressEventRecorder.events.first().message.topic)
            .isEqualTo("endereco_cliente_invalido_verificacao")
    }

    @Test
    fun shouldMarkPendingCustomerAddressAsInvalid_whenConsumerUnitIsInUnsupportedState() {
        val id = createCustomer(
            document = "12345678913",
            installationNumber = "INST-PENDING-SP",
            unitZipCode = "99999999",
        )
        fakePostalCodeLookupPort.unavailableZipCodes.clear()
        fakePostalCodeLookupPort.statesByZipCode["99999999"] = "SP"

        processPendingAddressVerificationsUseCase.processPending(10)

        val customer = customerRepository.findById(id).orElseThrow()
        assertThat(customer.addressVerified).isFalse()
        assertThat(customer.addressVerificationProcessed).isTrue()
        assertThat(invalidAddressEventRecorder.events).hasSize(1)
        assertThat(invalidAddressEventRecorder.events.first().message.reason)
            .contains("estado não atendido")
    }

    @Test
    fun shouldKeepPendingCustomerAddressReprocessable_whenViaCepIsStillUnavailable() {
        val id = createCustomer(
            document = "12345678914",
            installationNumber = "INST-PENDING-RETRY",
            customerZipCode = "99999999",
        )

        processPendingAddressVerificationsUseCase.processPending(10)

        val customer = customerRepository.findById(id).orElseThrow()
        assertThat(customer.addressVerified).isFalse()
        assertThat(customer.addressVerificationProcessed).isFalse()
        assertThat(invalidAddressEventRecorder.events).isEmpty()
    }

    @Test
    fun shouldSoftDeleteCustomer_whenDeleteEndpointIsCalled() {
        val id = createCustomer(document = "12345678904", installationNumber = "INST-DEL")

        mockMvc.perform(delete("/api/v1/customers/{id}", id).with(authenticatedUser()))
            .andExpect(status().isNoContent)

        mockMvc.perform(get("/api/v1/customers/{id}", id).with(authenticatedUser()))
            .andExpect(status().isNotFound)

        assertThat(customerRepository.findById(id).orElseThrow().active).isFalse()
    }

    @Test
    fun shouldReturnLatestTwentyCustomersInDescendingOrder() {
        (1..22).forEach {
            createCustomer(
                document = "000000000${it.toString().padStart(2, '0')}",
                installationNumber = "INST-LATEST-$it",
                unitZipCode = "20040002",
                customerZipCode = "20040002",
            )
        }

        mockMvc.perform(get("/api/v1/customers/latest").with(authenticatedUser()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(20))
            .andExpect(jsonPath("$[0].document").value("00000000022"))
    }

    private fun createCustomer(
        document: String,
        installationNumber: String,
        unitZipCode: String = "30130010",
        customerZipCode: String = "30130010",
    ): Long {
        val result = mockMvc.perform(
            post("/api/v1/customers")
                .with(authenticatedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        customerPayload(
                            document = document,
                            installationNumber = installationNumber,
                            unitZipCode = unitZipCode,
                            customerZipCode = customerZipCode,
                        ),
                    ),
                ),
        )
            .andExpect(status().isCreated)
            .andReturn()

        return objectMapper.readTree(result.response.contentAsString).get("id").asLong()
    }

    private fun authenticatedUser() = user("admin@desafio.local").roles("ADMIN")

    private fun customerPayload(
        document: String,
        installationNumber: String = "INST-1",
        unitZipCode: String = "30130010",
        customerZipCode: String = "30130010",
    ): Map<String, Any> =
        mapOf(
            "name" to "Maria Silva",
            "document" to document,
            "address" to addressPayload(customerZipCode),
            "consumerUnits" to listOf(
                mapOf(
                    "name" to "Minha casa",
                    "installationNumber" to installationNumber,
                    "address" to addressPayload(unitZipCode),
                ),
            ),
        )

    private fun addressPayload(zipCode: String): Map<String, String> =
        mapOf(
            "zipCode" to zipCode,
            "number" to "100",
            "complement" to "Apto 301",
        )

    @TestConfiguration
    class TestBeans {
        @Bean
        @Primary
        fun postalCodeLookupPort(): FakePostalCodeLookupPort = FakePostalCodeLookupPort()

        @Bean
        fun customerAnalysisEventRecorder(): CustomerAnalysisEventRecorder = CustomerAnalysisEventRecorder()

        @Bean
        fun invalidCustomerAddressVerificationEventRecorder(): InvalidCustomerAddressVerificationEventRecorder =
            InvalidCustomerAddressVerificationEventRecorder()
    }
}

class CustomerAnalysisEventRecorder {
    val events: MutableList<CustomerAnalysisRequestedEvent> = CopyOnWriteArrayList()

    @EventListener
    fun onApplicationEvent(event: CustomerAnalysisRequestedEvent) {
        events.add(event)
    }
}

class InvalidCustomerAddressVerificationEventRecorder {
    val events: MutableList<InvalidCustomerAddressVerificationEvent> = CopyOnWriteArrayList()

    @EventListener
    fun onApplicationEvent(event: InvalidCustomerAddressVerificationEvent) {
        events.add(event)
    }
}

class FakePostalCodeLookupPort : PostalCodeLookupPort {
    val statesByZipCode: MutableMap<String, String> = mutableMapOf()
    val unavailableZipCodes: MutableSet<String> = mutableSetOf()
    val notFoundZipCodes: MutableSet<String> = mutableSetOf()

    fun reset() {
        statesByZipCode.clear()
        statesByZipCode.putAll(
            mapOf(
                "30130010" to "MG",
                "20040002" to "RJ",
                "01001000" to "SP",
            ),
        )
        unavailableZipCodes.clear()
        unavailableZipCodes.add("99999999")
        notFoundZipCodes.clear()
    }

    override fun resolve(request: AddressLookupRequest): Address {
        val zipCode = request.zipCode.filter(Char::isDigit)
        if (zipCode in unavailableZipCodes) {
            throw PostalCodeUnavailableException("ViaCEP indisponível em teste")
        }
        if (zipCode in notFoundZipCodes) {
            throw PostalCodeNotFoundException(zipCode)
        }
        val state = statesByZipCode[zipCode] ?: "MG"

        return Address(
            zipCode = zipCode,
            street = "Rua Teste",
            neighborhood = "Centro",
            city = if (state == "MG") "Belo Horizonte" else "Cidade Teste",
            state = state,
            number = request.number,
            complement = request.complement,
        )
    }
}
