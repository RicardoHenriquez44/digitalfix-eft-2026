package com.digitalfix.bankpipeline;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class SlowSensorConsumer {
    @KafkaListener(topics = "sensor-topic", groupId = "analytics-group")
    public void listen(String message) {
        try {
            Thread.sleep(10);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}