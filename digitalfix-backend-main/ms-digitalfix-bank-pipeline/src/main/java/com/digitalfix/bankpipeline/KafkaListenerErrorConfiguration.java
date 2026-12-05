package com.digitalfix.bankpipeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaListenerErrorConfiguration {
    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaListenerErrorConfiguration.class);

    @Bean
    public CommonErrorHandler kafkaListenerErrorHandler() {
        return new DefaultErrorHandler((record, exception) -> LOGGER.error(
                "Se descarta el evento Kafka tras agotar reintentos: topic={}, partition={}, offset={}",
                record.topic(), record.partition(), record.offset(), exception),
                new FixedBackOff(1_000L, 2));
    }
}