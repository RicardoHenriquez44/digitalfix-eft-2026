package com.digitalfix.bankpipeline;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/test")
public class LoadTestController {
    private static final String TOPIC = "sensor-topic";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final int maxCount;

    public LoadTestController(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${digitalfix.load-test.max-count:500000}") int maxCount) {
        this.kafkaTemplate = kafkaTemplate;
        this.maxCount = maxCount;
    }

    @GetMapping("/start")
    public ResponseEntity<String> startLoadTest(
            @RequestParam(defaultValue = "10000") int count) {
        if (count < 1 || count > maxCount) {
            return ResponseEntity.badRequest()
                    .body("count debe estar entre 1 y " + maxCount);
        }

        long startTime = System.nanoTime();
        for (int index = 0; index < count; index++) {
            String message = "Sensor-Data-" + index + "-Payload-Voluminoso-Para-Llenar-Bytes";
            kafkaTemplate.send(TOPIC, "sensor-" + (index % 5), message);
        }

        long durationMs = Math.max(1, (System.nanoTime() - startTime) / 1_000_000);
        double throughput = count * 1000.0 / durationMs;
        return ResponseEntity.accepted().body(String.format(
                "%d mensajes encolados en %d ms. Throughput de envío: %.2f msg/sec",
                count, durationMs, throughput));
    }
}