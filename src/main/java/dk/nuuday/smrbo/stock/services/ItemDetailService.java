package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.security.AuthenticationService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.ItemDetailHistory;
import dk.nuuday.smrbo.stock.mappers.ItemDetailsMapper;
import dk.nuuday.smrbo.stock.model.item.ItemDetailHistoryResponse;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsUpdateRequest;
import dk.nuuday.smrbo.stock.repositories.ItemDetailHistoryRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.beanutils.BeanUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ItemDetailService {

    private final ItemDetailsRepository itemDetailsRepository;
    private final ItemDetailsMapper itemDetailsMapper;
    private final StoreItemService storeItemService;
    private final ItemDetailHistoryRepository itemDetailHistoryRepository;
    private final Tracer tracer;
    private final AuthenticationService authenticationService;

    public ItemDetails updateItemDetails(final String itemNumber, final ItemDetailsUpdateRequest request) throws InputErrorException, InternalErrorException {
        if (!authenticationService.isAdmin() || !authenticationService.isStoreAdmin()) {
            throw new InputErrorException("User is not authorized to update item details");
        }
        var itemDetail = requireOne(itemNumber);

        var changedProperties = getChangedProperties(itemDetail, request);
        changedProperties.forEach((key, value) -> {
            var itemDetailHistory = ItemDetailHistory.builder()
                .itemNumber(itemNumber)
                .property(key)
                .oldValue(value[0])
                .newValue(value[1])
                .build();
            itemDetailHistoryRepository.save(itemDetailHistory);
        });

        var updatedItemDetails = itemDetailsMapper.updateRequestToItemDetail(request, itemDetail);
        itemDetailsRepository.save(updatedItemDetails);
        return storeItemService.itemDetailsBuilder(itemNumber);
    }

    public ItemDetail requireOne(final String itemNumber) throws InputErrorException {
        return itemDetailsRepository.findFirstByItemNumber(itemNumber)
            .orElseThrow(() -> new InputErrorException("Item number not found in NuuStock: " + itemNumber));
    }

    public static <T> Map<String, String[]> getChangedProperties(T oldObject, T newObject) {
        Map<String, String[]> changedProperties = new HashMap<>();

        try {
            Map<String, String> oldValues = BeanUtils.describe(oldObject);
            Map<String, String> newValues = BeanUtils.describe(newObject);

            for (Map.Entry<String, String> entry : newValues.entrySet()) {
                String propertyName = entry.getKey();
                String newValue = entry.getValue();
                String oldValue = oldValues.get(propertyName);

                if (oldValue != null && newValue != null && !oldValue.equals(newValue)) {
                    changedProperties.put(propertyName, new String[]{oldValue, newValue});
                }
            }
        } catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException e) {
            log.error("Error getting changed properties", e);
        }

        return changedProperties;
    }

    public ItemDetailHistoryResponse getItemDetailHistory(@NotNull final String itemNumber,
                                                          final Integer page,
                                                          final Integer size,
                                                          Sort.Direction sortDirection) {

        final var direction = sortDirection != null ? sortDirection : Sort.Direction.DESC;
        final var pageable = PageRequest.of(page != null ? page : 0, size != null ? size : 100, Sort.by(new Sort.Order(direction, "id")));

        final var result = itemDetailHistoryRepository.findAllByItemNumber(itemNumber, pageable);

        return ItemDetailHistoryResponse.builder()
            .result(Result.SUCCESS)
            .totalNumberOfItems(result.getTotalElements())
            .pageSize(result.getSize())
            .pageNumber(result.getNumber())
            .totalNumberOfPages(result.getTotalPages())
            .message("Returning item detail history")
            .trackingId(getTrackingId())
            .history(result.getContent())
            .build();
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
