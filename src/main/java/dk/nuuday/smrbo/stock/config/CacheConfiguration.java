package dk.nuuday.smrbo.stock.config;

import dk.nuuday.smrbo.platform.caching.CacheConfigurationHelper;
import io.micrometer.core.instrument.Tag;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.actuate.metrics.cache.CacheMetricsRegistrar;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "hazelcast")
@RequiredArgsConstructor
public class CacheConfiguration {

    private final CacheMetricsRegistrar cacheMetricsRegistrar;
    private final CacheManager cacheManager;
    private final CacheConfigurationHelper instance;

    @PostConstruct
    public void configureCaches() {
        addCache("iris_item_itemnumber", 86400);
        addCache("iris_item_ean", 86400);
        addCache("iris_item_itemgroup", 86400);
        addCache("iris_item_cost_price", 86400);
        addCache("stores", 86400);
    }

    private void addCache(String cacheName, int ttl) {
        instance.addCache(cacheName, ttl, 200);
        this.cacheMetricsRegistrar.bindCacheToRegistry(cacheManager.getCache(cacheName), Tag.of("cacheManager", "cacheManager"));
    }
}
