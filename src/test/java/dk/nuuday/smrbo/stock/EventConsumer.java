package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import dk.nuuday.smrbo.stock.helper.TestMessageQueue;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;


@Component
@Data
@Slf4j
public class EventConsumer {
    private TestMessageQueue kafkaTestService = TestMessageQueue.getInstance();
    @KafkaListener(topics = "stock",groupId = "stockHandling")
    public void receive(AbstractStockEvent event) {
        log.info("received payload='{}'", event);
        kafkaTestService.add(event);
    }

}
