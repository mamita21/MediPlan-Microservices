package com.mediplan.notification;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

@Configuration
public class RedisStreamConfig {

    static final String STREAM = "appointment-events";
    static final String GROUP = "notification-group";
    private static final Logger log = LoggerFactory.getLogger(RedisStreamConfig.class);

    @Bean(initMethod = "start", destroyMethod = "stop")
    public StreamMessageListenerContainer<String, MapRecord<String, String, String>> streamContainer(
            RedisConnectionFactory connectionFactory,
            StringRedisTemplate redisTemplate,
            AppointmentEventListener listener) {

        createGroupIfNeeded(redisTemplate);

        var options = StreamMessageListenerContainer.StreamMessageListenerContainerOptions.builder()
                .pollTimeout(Duration.ofSeconds(1))
                .build();
        var container = StreamMessageListenerContainer.create(connectionFactory, options);

        // ">" (lastConsumed) : lire les événements pas encore traités par le groupe
        var request = StreamMessageListenerContainer.StreamReadRequest
                .builder(StreamOffset.create(STREAM, ReadOffset.lastConsumed()))
                .errorHandler(e -> {
                    log.warn("Lecture Redis impossible : {}", e.getMessage());
                    createGroupIfNeeded(redisTemplate);
                })
                .cancelOnError(e -> false) // continuer à écouter même après une panne de Redis
                .consumer(Consumer.from(GROUP, "notification-1"))
                .autoAcknowledge(true)
                .build();

        container.register(request, listener);
        return container;
    }

    private void createGroupIfNeeded(StringRedisTemplate redisTemplate) {
        try {
            // Crée le groupe (et le stream s'il n'existe pas), en partant du début
            redisTemplate.opsForStream().createGroup(STREAM, ReadOffset.from("0"), GROUP);
            log.info("Groupe {} créé sur le stream {}", GROUP, STREAM);
        } catch (Exception e) {
            // BUSYGROUP = le groupe existe déjà : c'est normal
            log.debug("Groupe non créé : {}", e.getMessage());
        }
    }
}