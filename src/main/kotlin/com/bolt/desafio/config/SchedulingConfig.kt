package com.bolt.desafio.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.TaskScheduler
import org.springframework.scheduling.annotation.SchedulingConfigurer
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler
import org.springframework.scheduling.config.ScheduledTaskRegistrar

@Configuration
class SchedulingConfig(
    private val addressVerificationProperties: AddressVerificationProperties,
) : SchedulingConfigurer {
    @Bean
    fun addressVerificationTaskScheduler(): ThreadPoolTaskScheduler =
        ThreadPoolTaskScheduler().apply {
            poolSize = addressVerificationProperties.schedulerPoolSize.coerceAtLeast(1)
            setThreadNamePrefix("address-verification-job-")
            setWaitForTasksToCompleteOnShutdown(true)
            setAwaitTerminationSeconds(10)
            initialize()
        }

    override fun configureTasks(taskRegistrar: ScheduledTaskRegistrar) {
        taskRegistrar.setTaskScheduler(addressVerificationTaskScheduler() as TaskScheduler)
    }
}
