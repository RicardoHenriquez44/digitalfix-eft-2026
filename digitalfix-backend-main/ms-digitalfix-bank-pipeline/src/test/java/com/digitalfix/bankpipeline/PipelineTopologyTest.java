package com.digitalfix.bankpipeline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.digitalfix.bankpipeline.config.PipelineTopology;
import java.util.Properties;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TopologyTestDriver;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonSerde;

class PipelineTopologyTest {
    @Test
    void filtersTransactionsAndEmitsUsdAlertsAndRunningTotals() {
        var builder = new org.apache.kafka.streams.StreamsBuilder();
        new PipelineTopology().kStreamPipeline(builder);

        Properties properties = new Properties();
        properties.put(StreamsConfig.APPLICATION_ID_CONFIG, "pipeline-test");
        properties.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");

        try (TopologyTestDriver driver = new TopologyTestDriver(builder.build(), properties)) {
            JsonSerde<Transaccion> transactionSerde = new JsonSerde<>(Transaccion.class);
            JsonSerde<AlertaFraude> alertSerde = new JsonSerde<>(AlertaFraude.class);
            JsonSerde<TotalUsuario> totalSerde = new JsonSerde<>(TotalUsuario.class);

            TestInputTopic<String, Transaccion> input = driver.createInputTopic(
                    "banco-transacciones", new StringSerializer(), transactionSerde.serializer());
            TestOutputTopic<String, AlertaFraude> alerts = driver.createOutputTopic(
                    "banco-alertas", new StringDeserializer(), alertSerde.deserializer());
            TestOutputTopic<String, TotalUsuario> totals = driver.createOutputTopic(
                    "banco-totales-usuario", new StringDeserializer(), totalSerde.deserializer());

            input.pipeInput("juan", transaction("juan", 500.0, "USD"));
            assertTrue(alerts.isEmpty());
            assertEquals(500.0, totals.readValue().getTotalUsd());

            input.pipeInput("juan", transaction("juan", 15_000.0, "CLP"));
            assertTrue(alerts.isEmpty());
            assertEquals(500.0 + 15_000.0 / 950.0, totals.readValue().getTotalUsd(), 0.000001);

            input.pipeInput("juan", transaction("juan", 15_000.0, "USD"));
            AlertaFraude alert = alerts.readValue();
            assertEquals("SOSPECHOSA", alert.getEstado());
            assertEquals(15_000.0, alert.getMonto());
            assertEquals(15_000.0, alert.getMontoUsd());
            assertEquals(15_500.0 + 15_000.0 / 950.0, totals.readValue().getTotalUsd(), 0.000001);

            input.pipeInput("juan", transaction("juan", 5.0, "USD"));
            input.pipeInput("juan", transaction("juan", -1.0, "USD"));
            assertTrue(alerts.isEmpty());
            assertTrue(totals.isEmpty());
        }
    }

    private Transaccion transaction(String user, double amount, String currency) {
        Transaccion transaction = new Transaccion();
        transaction.setUsuario(user);
        transaction.setMonto(amount);
        transaction.setOrigen("app");
        transaction.setMoneda(currency);
        transaction.setTimestamp(1L);
        return transaction;
    }
}