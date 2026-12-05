package com.digitalfix.rabbitadmin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.digitalfix.rabbitadmin.dto.BindingRequest;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.core.RabbitAdmin;

class RabbitAdminServiceTest {
    private static final String PREFIX = "digitalfix.test.";

    @Test
    void deletesBindingBetweenAllowedTestResources() {
        RabbitAdmin admin = mock(RabbitAdmin.class);
        RabbitAdminService service = new RabbitAdminService(admin, PREFIX);

        service.deleteBinding(new BindingRequest(
                "digitalfix.test.queue",
                "digitalfix.test.exchange",
                "order.created"));

        var bindingCaptor = org.mockito.ArgumentCaptor.forClass(Binding.class);
        verify(admin).removeBinding(bindingCaptor.capture());
        Binding binding = bindingCaptor.getValue();
        assertEquals("digitalfix.test.queue", binding.getDestination());
        assertEquals("digitalfix.test.exchange", binding.getExchange());
        assertEquals("order.created", binding.getRoutingKey());
    }

    @Test
    void refusesToDeleteBindingOutsideTestNamespace() {
        RabbitAdmin admin = mock(RabbitAdmin.class);
        RabbitAdminService service = new RabbitAdminService(admin, PREFIX);

        assertThrows(IllegalArgumentException.class, () -> service.deleteBinding(
                new BindingRequest(
                        "digitalfix.audit.queue",
                        "digitalfix.test.exchange",
                        "audit.created")));
        verifyNoInteractions(admin);
    }
}
