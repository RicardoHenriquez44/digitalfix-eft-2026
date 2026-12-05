package com.digitalfix.bankpipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

class LoadTestControllerTest {
    @Test
    void rejectsCountsOutsideConfiguredLimit() {
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        LoadTestController controller = new LoadTestController(kafkaTemplate, 100);

        var response = controller.startLoadTest(101);

        assertEquals(400, response.getStatusCode().value());
        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void enqueuesRequestedMessagesToSensorTopic() {
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        LoadTestController controller = new LoadTestController(kafkaTemplate, 100);

        var response = controller.startLoadTest(3);

        assertEquals(202, response.getStatusCode().value());
        verify(kafkaTemplate, times(3)).send(org.mockito.ArgumentMatchers.eq("sensor-topic"),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
    }
}