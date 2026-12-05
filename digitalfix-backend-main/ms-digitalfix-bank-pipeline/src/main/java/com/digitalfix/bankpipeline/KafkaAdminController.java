package com.digitalfix.bankpipeline;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AlterConfigOp;
import org.apache.kafka.clients.admin.Config;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.admin.ConsumerGroupListing;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.clients.admin.AlterConfigOp.OpType;
import org.apache.kafka.common.config.ConfigResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kafka")
public class KafkaAdminController {
    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaAdminController.class);
    private static final long ADMIN_TIMEOUT_SECONDS = 10;

    private final AdminClient adminClient;

    public KafkaAdminController(AdminClient adminClient) {
        this.adminClient = adminClient;
    }

    @GetMapping("/topics")
    public ResponseEntity<?> listarTopics() {
        try {
            Collection<String> names = adminClient.listTopics().names()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Map<String, TopicDescription> descriptions = adminClient.describeTopics(names)
                    .allTopicNames().get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Map<ConfigResource, Config> configs = adminClient.describeConfigs(names.stream()
                            .map(name -> new ConfigResource(ConfigResource.Type.TOPIC, name))
                            .toList())
                    .all().get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            List<TopicResponse> topics = descriptions.entrySet().stream()
                    .map(entry -> {
                        TopicDescription description = entry.getValue();
                        short replicas = description.partitions().stream()
                                .findFirst()
                                .map(partition -> (short) partition.replicas().size())
                                .orElse((short) 0);
                        Config config = configs.get(new ConfigResource(
                                ConfigResource.Type.TOPIC, entry.getKey()));
                        Map<String, String> values = config == null ? Map.of()
                                : config.entries().stream()
                                        .filter(configEntry -> configEntry.value() != null)
                                        .collect(java.util.stream.Collectors.toMap(
                                                ConfigEntry::name, ConfigEntry::value));
                        return new TopicResponse(entry.getKey(), description.partitions().size(),
                                replicas, values);
                    })
                    .toList();
            return ResponseEntity.ok(topics);
        } catch (Exception exception) {
            LOGGER.warn("No se pudieron consultar los topics de Kafka", exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudieron consultar los topics de Kafka");
        }
    }

    @PostMapping("/topics")
    public ResponseEntity<?> crearTopic(@RequestBody TopicRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()
                || request.partitions() == null || request.partitions() < 1
                || request.replicationFactor() == null || request.replicationFactor() < 1
                || request.replicationFactor() > Short.MAX_VALUE) {
            return ResponseEntity.badRequest()
                    .body("name, partitions y replicationFactor deben ser válidos");
        }

        try {
            NewTopic topic = new NewTopic(request.name(), request.partitions(),
                    request.replicationFactor().shortValue());
            if (request.configs() != null && !request.configs().isEmpty()) {
                topic.configs(request.configs());
            }
            adminClient.createTopics(List.of(topic)).all()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body("Topic creado: " + request.name());
        } catch (Exception exception) {
            LOGGER.warn("No se pudo crear el topic {}", request.name(), exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudo crear el topic solicitado");
        }
    }

    @PutMapping("/topics/{name}/configs")
    public ResponseEntity<?> actualizarConfigs(
            @PathVariable String name, @RequestBody Map<String, String> configs) {
        if (name.isBlank() || configs == null || configs.isEmpty()
                || configs.entrySet().stream().anyMatch(entry -> entry.getKey().isBlank()
                        || entry.getValue() == null)) {
            return ResponseEntity.badRequest().body("Se requiere el topic y al menos una configuración válida");
        }

        try {
            ConfigResource resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
            List<AlterConfigOp> operations = configs.entrySet().stream()
                    .map(entry -> new AlterConfigOp(
                            new ConfigEntry(entry.getKey(), entry.getValue()), OpType.SET))
                    .toList();
            adminClient.incrementalAlterConfigs(Map.of(resource, operations)).all()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return ResponseEntity.ok("Configuraciones actualizadas para " + name);
        } catch (Exception exception) {
            LOGGER.warn("No se pudieron actualizar las configuraciones del topic {}", name, exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudieron actualizar las configuraciones del topic");
        }
    }

        @DeleteMapping("/topics/{name}/configs/{key}")
        public ResponseEntity<?> eliminarConfig(
                        @PathVariable String name, @PathVariable String key) {
                if (name.isBlank() || key.isBlank()) {
                        return ResponseEntity.badRequest().body("El topic y la configuración son obligatorios");
                }

                try {
                        ConfigResource resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
                        AlterConfigOp operation = new AlterConfigOp(
                                        new ConfigEntry(key, null), OpType.DELETE);
                        adminClient.incrementalAlterConfigs(Map.of(resource, List.of(operation))).all()
                                        .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                        return ResponseEntity.noContent().build();
                } catch (Exception exception) {
                        LOGGER.warn("No se pudo restablecer la configuración {} del topic {}", key, name, exception);
                        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                                        .body("No se pudo restablecer la configuración del topic");
                }
        }

    @DeleteMapping("/topics/{name}")
    public ResponseEntity<?> eliminarTopic(@PathVariable String name) {
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body("El nombre del topic es obligatorio");
        }

        try {
            adminClient.deleteTopics(List.of(name)).all()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return ResponseEntity.noContent().build();
        } catch (Exception exception) {
            LOGGER.warn("No se pudo eliminar el topic {}", name, exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudo eliminar el topic solicitado");
        }
    }

    @GetMapping("/consumer-groups")
    public ResponseEntity<?> listarConsumerGroups() {
        try {
            Collection<ConsumerGroupListing> groups = adminClient.listConsumerGroups().all()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            List<ConsumerGroupResponse> responses = groups.stream()
                    .map(group -> new ConsumerGroupResponse(group.groupId(),
                            group.state().map(Enum::name).orElse("UNKNOWN")))
                    .toList();
            return ResponseEntity.ok(responses);
        } catch (Exception exception) {
            LOGGER.warn("No se pudieron consultar los consumer groups de Kafka", exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("No se pudieron consultar los consumer groups de Kafka");
        }
    }

    public record TopicRequest(
            String name,
            Integer partitions,
            Integer replicationFactor,
            Map<String, String> configs) {}

    public record TopicResponse(
            String name,
            int partitions,
            short replicationFactor,
            Map<String, String> configs) {}

    public record ConsumerGroupResponse(String groupId, String state) {}
}