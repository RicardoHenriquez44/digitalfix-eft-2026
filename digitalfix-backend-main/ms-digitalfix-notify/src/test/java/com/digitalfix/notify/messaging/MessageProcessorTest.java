package com.digitalfix.notify.messaging;

import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class MessageProcessorTest {

    @Test
    void acknowledgesMessageAfterSuccessfulProcessing() throws IOException {
        Channel channel = mock(Channel.class);
        Message message = message("evento valido", 41L);
        MessageProcessor processor = new MessageProcessor(3, 0);

        processor.process("TEST", message, channel, payload -> assertEquals("evento valido", payload));

        verify(channel).basicAck(41L, false);
        verify(channel, never()).basicNack(41L, false, false);
    }

    @Test
    void rejectsWithoutRequeueAfterExhaustingRetries() throws IOException {
        Channel channel = mock(Channel.class);
        Message message = message("evento invalido", 42L);
        MessageProcessor processor = new MessageProcessor(3, 0);
        AtomicInteger attempts = new AtomicInteger();

        processor.process("TEST", message, channel, payload -> {
            attempts.incrementAndGet();
            throw new IllegalArgumentException(payload);
        });

        assertEquals(3, attempts.get());
        verify(channel).basicNack(42L, false, false);
        verify(channel, never()).basicAck(42L, false);
    }

    private Message message(String payload, long deliveryTag) {
        MessageProperties properties = new MessageProperties();
        properties.setDeliveryTag(deliveryTag);
        return new Message(payload.getBytes(StandardCharsets.UTF_8), properties);
    }
}
