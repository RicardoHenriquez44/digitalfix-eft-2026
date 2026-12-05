package com.digitalfix.bankpipeline.config;

import com.digitalfix.bankpipeline.AlertaFraude;
import com.digitalfix.bankpipeline.CurrencyConverter;
import com.digitalfix.bankpipeline.TotalUsuario;
import com.digitalfix.bankpipeline.Transaccion;
import java.util.Map;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.Produced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerde;

@Configuration
@EnableKafkaStreams
public class PipelineTopology {
    @Bean
    public KStream<String, Transaccion> kStreamPipeline(StreamsBuilder builder) {
        JsonSerde<Transaccion> transaccionSerde = jsonSerde(Transaccion.class);
        JsonSerde<AlertaFraude> alertaSerde = jsonSerde(AlertaFraude.class);
        JsonSerde<TotalUsuario> totalSerde = jsonSerde(TotalUsuario.class);

        KStream<String, Transaccion> streamEntrada = builder.stream(
                "banco-transacciones",
                Consumed.with(Serdes.String(), transaccionSerde));

        KStream<String, Transaccion> transaccionesValidas = streamEntrada
                .filter((key, tx) -> tx != null
                        && tx.getUsuario() != null
                        && !tx.getUsuario().isBlank()
                        && tx.getMonto() != null
                        && Double.isFinite(tx.getMonto())
                        && tx.getMonto() >= 10)
                .mapValues(tx -> {
                    Transaccion enriquecida = new Transaccion(tx);
                    enriquecida.setMontoUsd(CurrencyConverter.toUsd(
                            tx.getMonto(), tx.getMoneda()));
                    return enriquecida;
                });

        KStream<String, AlertaFraude> alertasStream = transaccionesValidas
                .filter((key, tx) -> tx.getMontoUsd() > 10_000)
                .mapValues(tx -> new AlertaFraude(
                        tx.getUsuario(),
                        tx.getMonto(),
                        tx.getMontoUsd(),
                        "Transacción inusualmente alta en " + tx.getOrigen(),
                        "ALTA",
                        "SOSPECHOSA",
                        tx.getTimestamp()));

        alertasStream
                .peek((key, alerta) -> System.out.println(
                        "ALERTA GENERADA: " + alerta.getMotivo()))
                .to("banco-alertas", Produced.with(Serdes.String(), alertaSerde));

        transaccionesValidas
                .groupByKey(Grouped.with(Serdes.String(), transaccionSerde))
                .aggregate(
                        () -> new TotalUsuario(null, 0.0),
                        (usuario, tx, total) -> new TotalUsuario(
                                usuario,
                                total.getTotalUsd() + tx.getMontoUsd()),
                        Materialized.with(Serdes.String(), totalSerde))
                .toStream()
                .to("banco-totales-usuario", Produced.with(Serdes.String(), totalSerde));

        transaccionesValidas.peek((key, tx) -> System.out.println(
                "Transacción procesada: " + tx.getMonto() + " " + tx.getMoneda()
                        + " (USD " + tx.getMontoUsd() + ")"));

        return streamEntrada;
    }

    private <T> JsonSerde<T> jsonSerde(Class<T> type) {
        JsonSerde<T> serde = new JsonSerde<>(type);
        serde.configure(Map.of(JsonDeserializer.TRUSTED_PACKAGES, "com.digitalfix.bankpipeline"), false);
        return serde;
    }
}