package dk.nuuday.smrbo.stock.helper;

import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

@Slf4j
public class TestMessageQueue {
    private static TestMessageQueue instance = null;
    public static final int MESSAGE_WAIT_TIMEOUT = 1000;
    private final BlockingQueue<AbstractStockEvent> events = new LinkedBlockingQueue<>();

    public AbstractStockEvent getEvent() throws InterruptedException {
        log.info("Polling events with size {}", events.size());
        int maxRetries = 10;
        for (int retryCount = 0; retryCount <= maxRetries; retryCount++) {
            AbstractStockEvent event = events.poll(MESSAGE_WAIT_TIMEOUT, TimeUnit.MILLISECONDS);
            if (event != null) {
                log.info("Got event {}", event);
                return event;
            } else {
                log.info("Retry {} again, size is now {}", retryCount, events.size());
            }
        }
        return null;
    }

    public void add(AbstractStockEvent event) {
        events.add(event);
        log.info("New size: {}", events.size());
    }

    public void clear() {
        events.clear();
    }

    private TestMessageQueue() {
    }

    public static TestMessageQueue getInstance() {
        if (instance == null) {
            instance = new TestMessageQueue();
        }
        return instance;
    }
}
