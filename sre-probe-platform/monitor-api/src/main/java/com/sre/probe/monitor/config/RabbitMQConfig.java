package com.sre.probe.monitor.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "probe.exchange";
    public static final String QUEUE = "probe.queue";
    public static final String ROUTING_KEY = "probe.execute";

    @Bean
    DirectExchange probeExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    Queue probeQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    Binding probeBinding(Queue probeQueue, DirectExchange probeExchange) {
        return BindingBuilder.bind(probeQueue).to(probeExchange).with(ROUTING_KEY);
    }

    @Bean
    Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                  Jackson2JsonMessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
