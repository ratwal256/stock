package dk.nuuday.smrbo.stock.services.facade;

import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.model.store.StoreResponse;
import dk.nuuday.smrbo.stock.model.store.StoreStatus;
import dk.nuuday.smrbo.store.StoreManagementApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@CacheConfig(cacheNames = "stores")
public class StoreFacadeService {

    private final StoreManagementApi storeManagementApi;

    @Cacheable(key = "#storeId")
    public StoreDetails getStore(final Integer storeId) {
        log.info("Getting storeId {}", storeId);
        StoreResponse store = storeManagementApi.findStore(storeId);
        if (store.getStores() != null && !store.getStores().isEmpty()) {
            return store.getStores().get(0);
        }
        return null;
    }

    @Cacheable(key = "'stores'")
    public List<StoreDetails> getStores() {
        log.info("Getting stores");
        return storeManagementApi.getAllStores().getStores();
    }

    public StoreDetails updateStoreStatus(
        final Integer storeId,
        final StoreStatus status) {

        log.info(">>> updateStoreStatus, storeId {}, status {}", storeId, status);

        StoreResponse response =
            storeManagementApi.updateStoreStatus(storeId, status.name());

        if (response.getStores() != null && !response.getStores().isEmpty()) {
            log.info("<<< updateStoreStatus");
            return response.getStores().get(0);
        }

        log.warn("No store returned after updating status for storeId {}", storeId);
        return null;
    }
}
