package com.sre.probe.monitor.service;

import com.sre.probe.monitor.dto.CreateTargetRequest;
import com.sre.probe.monitor.dto.ProbeTargetResponse;
import com.sre.probe.monitor.dto.RunProbeResponse;
import com.sre.probe.monitor.dto.ToggleEnabledRequest;
import com.sre.probe.monitor.entity.ProbeTarget;
import com.sre.probe.monitor.exception.TargetNotFoundException;
import com.sre.probe.monitor.messaging.ProbeMessage;
import com.sre.probe.monitor.repository.ProbeTargetRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static com.sre.probe.monitor.config.RabbitMQConfig.EXCHANGE;
import static com.sre.probe.monitor.config.RabbitMQConfig.ROUTING_KEY;

@Service
@Transactional
public class ProbeTargetService {

    private final ProbeTargetRepository repository;
    private final UrlValidator urlValidator;
    private final RabbitTemplate rabbitTemplate;

    public ProbeTargetService(ProbeTargetRepository repository, UrlValidator urlValidator,
                              RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.urlValidator = urlValidator;
        this.rabbitTemplate = rabbitTemplate;
    }

    public ProbeTargetResponse create(CreateTargetRequest request) {
        urlValidator.validate(request.url());

        ProbeTarget entity = new ProbeTarget();
        entity.setName(request.name());
        entity.setUrl(request.url());
        entity.setIntervalSeconds(request.intervalSeconds());
        entity.setTimeoutMillis(request.timeoutMillis());
        entity.setExpectedStatusMin(request.expectedStatusMin());
        entity.setExpectedStatusMax(request.expectedStatusMax());

        ProbeTarget saved = repository.save(entity);
        return ProbeTargetResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<ProbeTargetResponse> list(Pageable pageable) {
        return repository.findAll(pageable).map(ProbeTargetResponse::from);
    }

    @Transactional(readOnly = true)
    public ProbeTargetResponse get(String targetId) {
        ProbeTarget entity = repository.findById(targetId)
                .orElseThrow(() -> new TargetNotFoundException(targetId));
        return ProbeTargetResponse.from(entity);
    }

    public ProbeTargetResponse update(String targetId, CreateTargetRequest request) {
        urlValidator.validate(request.url());

        ProbeTarget entity = repository.findById(targetId)
                .orElseThrow(() -> new TargetNotFoundException(targetId));

        entity.setName(request.name());
        entity.setUrl(request.url());
        entity.setIntervalSeconds(request.intervalSeconds());
        entity.setTimeoutMillis(request.timeoutMillis());
        entity.setExpectedStatusMin(request.expectedStatusMin());
        entity.setExpectedStatusMax(request.expectedStatusMax());

        ProbeTarget saved = repository.save(entity);
        return ProbeTargetResponse.from(saved);
    }

    public ProbeTargetResponse toggleEnabled(String targetId, ToggleEnabledRequest request) {
        ProbeTarget entity = repository.findById(targetId)
                .orElseThrow(() -> new TargetNotFoundException(targetId));

        entity.setEnabled(request.enabled());

        ProbeTarget saved = repository.save(entity);
        return ProbeTargetResponse.from(saved);
    }

    public void delete(String targetId) {
        if (!repository.existsById(targetId)) {
            throw new TargetNotFoundException(targetId);
        }
        repository.deleteById(targetId);
    }

    public RunProbeResponse run(String targetId) {
        ProbeTarget entity = repository.findById(targetId)
                .orElseThrow(() -> new TargetNotFoundException(targetId));

        String executionId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        ProbeMessage message = new ProbeMessage(
                executionId,
                entity.getTargetId(),
                entity.getName(),
                entity.getUrl(),
                entity.getTimeoutMillis(),
                entity.getExpectedStatusMin(),
                entity.getExpectedStatusMax(),
                now
        );

        rabbitTemplate.convertAndSend(EXCHANGE, ROUTING_KEY, message);

        return new RunProbeResponse(executionId, targetId, "ACCEPTED");
    }
}
