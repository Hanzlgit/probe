package com.sre.probe.worker.messaging;

import com.rabbitmq.client.Channel;
import com.sre.probe.worker.entity.ProbeResult;
import com.sre.probe.worker.repository.ProbeResultRepository;
import com.sre.probe.worker.service.ProbeExecutionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;

@Component
public class ProbeResultConsumer {

    private static final Logger log = LoggerFactory.getLogger(ProbeResultConsumer.class);

    private final ProbeExecutionService executionService;
    private final ProbeResultRepository repository;

    public ProbeResultConsumer(ProbeExecutionService executionService,
                               ProbeResultRepository repository) {
        this.executionService = executionService;
        this.repository = repository;
    }

    @RabbitListener(queues = "#{probeQueue.name}", ackMode = "MANUAL")
    @Transactional
    public void onMessage(ProbeMessage message, Channel channel,
                          @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag)
            throws IOException {

        log.info("Received probe: executionId={} targetId={}", message.executionId(), message.targetId());

        ProbeResult result = new ProbeResult();
        result.setExecutionId(message.executionId());
        result.setTargetId(message.targetId());
        result.setTargetName(message.name());
        result.setTargetUrl(message.url());
        result.setTimeoutMillis(message.timeoutMillis());
        result.setExpectedStatusMin(message.expectedStatusMin());
        result.setExpectedStatusMax(message.expectedStatusMax());
        result.setScheduledAt(message.scheduledAt());

        try {
            executionService.execute(result);
            repository.save(result);
            channel.basicAck(deliveryTag, false);
            log.info("Probe completed: executionId={} status={} durationMs={}",
                    result.getExecutionId(), result.getTargetStatus(), result.getDurationMs());
        } catch (Exception e) {
            log.error("Failed to process probe executionId={}: {}", message.executionId(), e.getMessage());
            // Do not ack — message will be redelivered
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
