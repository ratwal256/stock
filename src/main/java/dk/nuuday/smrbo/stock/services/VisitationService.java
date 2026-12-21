package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.mappers.VisitationItemMapper;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.VisitationItem;
import dk.nuuday.smrbo.stock.model.item.VisitationItemResponse;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;

import static dk.nuuday.smrbo.stock.model.item.ItemEventType.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class VisitationService {
    private final StockItemRepository stockItemRepository;
    private final VisitationItemMapper visitationItemMapper;
    private final StoreFacadeService storeFacadeService;
    private final StoreItemService storeItemService;

    public VisitationItemResponse listVisitation(final Integer storeId,
                                                 final ItemReturnEnums.ReturnReason reason,
                                                 final String searchInput,
                                                 final Integer pageNumber,
                                                 final Integer pageSize,
                                                 final String trackingId) throws InternalErrorException {
        log.info(">>> listVisitation");
        final var page =
            PageRequest.of(pageNumber, pageSize);
        if (reason != null) {
            return getVisitationList(stockItemRepository.getVisitationItemEvents(storeId, ItemEventKeyType.REASON, reason.toString(), convertSearchTerm(searchInput), page), trackingId);
        }
        return getVisitationList(stockItemRepository.getVisitationItemEvents(storeId, null, null, convertSearchTerm(searchInput), page), trackingId);
    }

    private VisitationItemResponse getVisitationList(final Page<StockItem> results, final String trackingId) throws InternalErrorException {
        log.info(">>>getVisitationList");
        var visitationItems = new ArrayList<VisitationItem>();
        for (StockItem stockItem : results) {
            var store = storeFacadeService.getStore(stockItem.getStoreId());
            var itemDetail = storeItemService.itemDetailsBuilder(stockItem.getItemNumber());
            var latestStockItemEvent = stockItem.getItemEvents().stream().max(Comparator.comparing(StockItemEvent::getId));
            var events = stockItem.getItemEvents();
            var returnReason = events.stream()
                .filter(event -> event.getEvent().equals(ITEM_MOVED_TO_VISITATION))  // Filter for the specific event type
                .map(StockItemEvent::getValue)
                .findFirst()
                .orElse(null);

            var itemReturnEvent = stockItem.getItemEvents().stream()
                .filter(stockItemEvent -> stockItemEvent.getEvent().equals(OWNED_ITEM_RETURNED_BY_CUSTOMER)
                                          || stockItemEvent.getEvent().equals(RENTED_ITEM_RETURNED_BY_CUSTOMER))
                .max(Comparator.comparing(StockItemEvent::getId));
            var ticketId = itemReturnEvent.map(StockItemEvent::getValue).orElse(null);

            var visitationItem = VisitationItem.builder()
                .itemDetails(itemDetail)
                .storeId(stockItem.getStoreId())
                .itemNumber(stockItem.getItemNumber())
                .location(stockItem.getLocation())
                .storeName(store != null ? store.getName() : null)
                .ticketId(ticketId)
                .returnDate(latestStockItemEvent.map(StockItemEvent::getCreatedAt).orElse(null))
                .items(visitationItemMapper.mapStockItemDetailsToSerialDetails(stockItem.getItemDetails()))
                .reason(returnReason)
                .build();
            visitationItems.add(visitationItem);
        }
        if (visitationItems.isEmpty()) {
            log.info("Item not found.");
            return VisitationItemResponse.builder()
                .message("No items found.")
                .result(Result.SUCCESS)
                .items(visitationItems)
                .trackingId(trackingId)
                .build();
        }
        log.info("Item found.");
        return VisitationItemResponse.builder()
            .message("Items found.")
            .result(Result.SUCCESS)
            .items(visitationItems)
            .pageNumber(results.getNumber())
            .pageSize(results.getSize())
            .totalNumberOfItems(results.getTotalElements())
            .totalNumberOfPages(results.getTotalPages())
            .lastPage(results.isLast())
            .trackingId(trackingId)
            .build();
    }

    @Nullable
    private static String convertSearchTerm(String input) {
        if (input != null) {
            return "%" + input + "%";
        }
        return null;
    }
}
