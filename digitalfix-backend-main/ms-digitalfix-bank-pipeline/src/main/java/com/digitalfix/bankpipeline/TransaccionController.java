package com.digitalfix.bankpipeline;

import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/banco")
public class TransaccionController {
    private final KafkaTemplate<String, Transaccion> kafkaTemplate;

    public TransaccionController(KafkaTemplate<String, Transaccion> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @PostMapping("/transaccion")
    public ResponseEntity<String> enviarTransaccion(@RequestBody Transaccion transaccion) {
        if (transaccion.getUsuario() == null || transaccion.getUsuario().isBlank()
                || transaccion.getOrigen() == null || transaccion.getOrigen().isBlank()
                || transaccion.getMonto() == null
                || !Double.isFinite(transaccion.getMonto())) {
            return ResponseEntity.badRequest().body(
                    "usuario, origen y monto válido son obligatorios");
        }

        try {
            CurrencyConverter.toUsd(transaccion.getMonto(), transaccion.getMoneda());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }

        if (transaccion.getMoneda() == null || transaccion.getMoneda().isBlank()) {
            transaccion.setMoneda("USD");
        }
        if (transaccion.getTimestamp() == null) {
            transaccion.setTimestamp(System.currentTimeMillis());
        }

        try {
            kafkaTemplate.send("banco-transacciones", transaccion.getUsuario(), transaccion)
                    .get(5, TimeUnit.SECONDS);
            return ResponseEntity.accepted().body("Transacción enviada a Kafka");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudo enviar la transacción a Kafka");
        } catch (Exception exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudo enviar la transacción a Kafka");
        }
    }
}