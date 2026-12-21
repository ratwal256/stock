package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.events.accounting.AbstractAccountingEvent;
import dk.nuuday.smrbo.events.stock.CreateDeviceReturnCommand;
import dk.nuuday.smrbo.events.stock.DeviceReturnStatusNotification;
import dk.nuuday.smrbo.events.stock.ReturnItem;
import dk.nuuday.smrbo.events.stock.SerialDetail;
import dk.nuuday.smrbo.platform.authentication.TokenProviderService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.mappers.ReturnItemsMapper;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.ReturnItemReference;
import dk.nuuday.smrbo.stock.model.returns.CancelReturnItemsResponse;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.Label;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsResponse;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.ReturnItemCallbackRepository;
import dk.nuuday.smrbo.stock.repositories.ReturnItemsRepository;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.stock.services.facade.PostNordServiceFacade;
import io.micrometer.observation.annotation.Observed;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static dk.nuuday.smrbo.stock.model.StatusType.PENDING_SHIPMENT;
import static dk.nuuday.smrbo.stock.model.StatusType.VISITATION;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReturnItemService {
    private final StockItemService stockItemService;
    private final IrisServiceFacade irisServiceFacade;
    private final EventPublisherService eventPublisherService;
    private final PostNordServiceFacade postNordServiceFacade;
    private final ReturnItemsMapper returnItemsMapper;
    private final ReturnItemsRepository returnItemsRepository;
    private final TokenProviderService tokenProviderService;
    private final RestTemplate restTemplate;
    private final KafkaTemplate<String, CreateDeviceReturnCommand> kafkaTemplate;
    private final ItemDetailService itemDetailService;
    private final AccountingEventService accountingEventService;
    public static final Integer ITEM_RETURN_SHADOW_STORE_ID = 7800;
    public static final String ACCOUNTING_KAFKA_TOPIC = "accounting";
    private final KafkaTemplate<String, AbstractAccountingEvent> accountingEventKafkaTemplate;
    private final ReturnItemCallbackService returnItemCallbackService;
    private final ReturnItemCallbackRepository returnItemCallbackRepository;

    @Observed
    public ReturnItemsResponse returnViaPost(final ReturnItemsRequest request) throws InputErrorException, InternalErrorException {
        log.info("Return item via post");
        final var returnStatus = request.getReturnStatus();
        final var returnType = request.getReturnType();
        final var equipmentType = request.getEquipmentType();


        //create shipment with return label
        if (equipmentType == ItemReturnEnums.ReturnEquipmentType.RENTED) {

            // Step 1: Validate and prepare items
            for (var item : request.getItems()) {
                setReferenceIfNotPresentReturn(request, item);

                if (returnItemsRepository.findById(item.getReference()).isPresent()) {
                    log.error("Return item already exists with Reference: {}", item.getReference());
                    throw new InputErrorException("Return item already exists with Reference: " + item.getReference());
                }

                if (item.getSerialDetail() != null) {
                    for (var serialDetail : item.getSerialDetail()) {
                        if (serialDetail.getType() == ItemDetailType.SERIALNO &&
                            serialDetail.getValue() != null &&
                            serialDetail.getValue().contains("/")) {
                            serialDetail.setValue(serialDetail.getValue().replace("/", "-"));
                        }
                    }
                }
            }

            // Generate return label ONCE
            final var returnLabel = generateLabel(request);

            // Save each item to the DB
            for (Item item : request.getItems()) {
                returnItemsRepository.save(returnItemsMapper.mapItemToReturnItemPost(request, item));
            }

            createDeviceReturnRequest(request, returnLabel, request.getItems());

            return ReturnItemsResponse.builder()
                .result(Result.SUCCESS)
                .message("Warehouse notified about device return via POST")
                .label(returnLabel)
                .items(request.getItems())
                .build();

        } else if (equipmentType == ItemReturnEnums.ReturnEquipmentType.OWNED) {
            return ReturnItemsResponse.builder()
                .result(Result.SUCCESS)
                .items(request.getItems())
                .message("Items Returned Successful")
                .build();
        } else {
            log.error("Invalid input, EquipmentType, ReturnType or StatusType not supported:{} {} {}", equipmentType, returnType, returnStatus);
            return ReturnItemsResponse.builder()
                .result(Result.INPUT_ERROR)
                .message("Items Returned Failed")
                .build();
        }
    }

    private void createDeviceReturnRequest(final ReturnItemsRequest request, final Label returnLabel, List<Item> items) {
        var command = CreateDeviceReturnCommand.builder()
            .trackingNumber(returnLabel.getTrackingNumber())
            .items(request.getItems().stream().map(this::itemToReturnItem).toList())
            .rootReference(request.getRootReference())
            .build();
        log.info("createDeviceReturnRequest {} ", command);

        kafkaTemplate.send("return-items", command);
    }

    private ReturnItem itemToReturnItem(final Item item) {
        return ReturnItem.builder()
            .itemNumber(item.getItemNumber())
            .reference(item.getReference())
            .serialDetails(item.getSerialDetail() != null ? item.getSerialDetail().stream().map(serialDetail ->
                SerialDetail.builder()
                    .type(serialDetail.getType().name())
                    .value(serialDetail.getValue())
                    .build()).toList() : null)
            .build();
    }

    @Observed
    public ReturnItemsResponse returnViaStore(final ReturnItemsRequest request) throws InputErrorException {
        log.info("Request store id :{} ", request.getStoreId());
        if (request.getStoreId() != null && request.getStoreId() == -1) {
            log.info("Set store id to shadow store:{}", ITEM_RETURN_SHADOW_STORE_ID);
            request.setStoreId(ITEM_RETURN_SHADOW_STORE_ID);
        }
        List<Item> processedItems = new ArrayList<>();
        for (var item : request.getItems()) {
            setReferenceIfNotPresentReturn(request, item);
            final var returnItem = returnItemsRepository.findById(item.getReference());
            if (returnItem.isPresent()) {
                log.warn("Return item already exists for item reference: {}", item.getReference());
                return ReturnItemsResponse.builder()
                    .items(processedItems)
                    .result(Result.INPUT_ERROR)
                    .message("Return item already exists for one or more items")
                    .build();
            }
            if (item.getSerialDetail() != null) {
                for (dk.nuuday.smrbo.stock.model.item.SerialDetail serialDetail : item.getSerialDetail()) {
                    if (serialDetail.getType() == ItemDetailType.SERIALNO && serialDetail.getValue() != null && serialDetail.getValue().contains("/")) {
                        serialDetail.setValue(serialDetail.getValue().replace("/", "-"));
                    }
                }
            }
            returnItemsRepository.save(returnItemsMapper.mapItemToReturnItem(request, item));
            addReturnedItemToStock(item, request);
            // Add the item to the list of processed items
            processedItems.add(item);
        }

        return ReturnItemsResponse.builder()
            .items(processedItems)
            .result(Result.SUCCESS)
            .message("Items Returned Successful")
            .build();
    }

    public void addReturnedItemToStock(final Item returnItem, final ReturnItemsRequest request) throws InputErrorException {
        final var itemNumber = returnItem.getItemNumber();
        final var equipmentType = request.getEquipmentType();

        List<StockItem> stockItemsToAdd = new ArrayList<>();
        // Check that the itemNumber exists in item_details
        var itemDetails = itemDetailService.requireOne(itemNumber);
        final var returnItemSerialDetail = returnItem.getSerialDetail();
        final var hasSerialDetails = returnItemSerialDetail != null && !returnItemSerialDetail.isEmpty();
        if (itemDetails.getItemSerialType() != ItemDetailType.NONE && !hasSerialDetails && ItemReturnEnums.ReturnEquipmentType.RENTED != equipmentType) {
            log.error("Item is serialized, but no serial details found: {}", itemNumber);
            throw new InputErrorException("Item is serialized, but no serial details found");
        }
        if (hasSerialDetails) {
            addSerializedStockItem(returnItem, itemNumber, stockItemsToAdd, request);
        } else {
            addStockItem(returnItem, itemNumber, stockItemsToAdd, request);
        }
        List<StockItem> stockItems = stockItemService.saveStockItemEntity(stockItemsToAdd);
        eventPublisherService.publishReturnItems(request, returnItem);
        if (!stockItems.isEmpty()) {
            StockItem stockItem = stockItems.getFirst();
            if (stockItem != null) {
                log.info("Publish accounting event on item return.");
                var accountingEvent = accountingEventService.handleReturnItem(stockItem);
                accountingEventKafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, accountingEvent);
                if (ItemReturnEnums.ReturnEquipmentType.RENTED == equipmentType) {
                    log.info("Remove item from stock, equipmentType {}", equipmentType);
                    stockItem.setRemoved(LocalDateTime.now());
                    stockItemService.createStockItemEvents(stockItem, ItemEventKeyType.REASON, "Rented device returned.", ItemEventType.ITEM_DISCARDED);

                    if(request.getItems().getFirst().getReturnStatus() !=null && request.getItems().getFirst().getReturnStatus().equals(ItemReturnEnums.ReturnStatus.TO_BE_SENT_TO_WAREHOUSE)) {
                        stockItemService.saveStockItemEntity(stockItem);
                    }else {
                        stockItem.setStatus(StatusType.DISCARDED);
                        stockItemService.saveStockItemEntity(stockItem);
                        accountingEventService.handleItemStatusChange(stockItem, VISITATION,StatusType.DISCARDED, ItemEventType.ITEM_DISCARDED, equipmentType);
                    }
                    var removeItemRequest = returnItemsMapper.toRemoveItemRequest(request);
                    eventPublisherService.publishRemoveItems(removeItemRequest);
                }
            }

        }
        returnItemsMapper.mapStockItemsToItems(stockItems);
    }

    private void addSerializedStockItem(final Item returnItem, final String itemNumber, final List<StockItem> stockItemsToAdd, final ReturnItemsRequest request) throws InputErrorException {
        setReferenceIfNotPresent(request);
        final var serialDetails = returnItem.getSerialDetail();
        final var stockItem = stockItemService.findStockItemBySerialDetails(serialDetails);
        if (stockItem == null) {
            log.info("No Stock Item details found, creating new stock item and stock item details.");
            var itemDetails = itemDetailService.requireOne(itemNumber);
            final var newStockItem = stockItemService.createStockItem(itemNumber, request.getStoreId(), itemDetails.getCostPrice());
            if (itemDetails.getItemSerialType() == ItemDetailType.IMEI) {
                var firstImei = serialDetails.stream().filter(detail -> detail.getType() == ItemDetailType.IMEI).findFirst().orElseThrow(() -> new InputErrorException("Serial Details should contain at least one IMEI for IMEI items"));
                stockItemService.createStockItemDetail(newStockItem, new dk.nuuday.smrbo.stock.model.item.SerialDetail(ItemDetailType.IMEI, firstImei.getValue()));
            } else {
                returnItem.getSerialDetail().forEach(serialDetail -> stockItemService.createStockItemDetail(newStockItem, serialDetail));
            }
            updateStockItemStatus(newStockItem, request);
            updateStockItemEvents(newStockItem, request,returnItem);
            stockItemsToAdd.add(newStockItem);

        } else if (stockItem.getRemoved() == null) {
            log.error("Cannot init return flow. Stock item is already in stock: {} {}", stockItem, serialDetails);
            throw new InputErrorException("Cannot init return flow. Stock item is already in stock:" + stockItem + serialDetails);
        } else if (stockItemService.validateStockItem(stockItem, serialDetails)) {
            log.info("Stock Item details found, creating new Stock item with old Stock item details");
            stockItem.setRemoved(null);
            stockItem.setUpdatedAt(LocalDateTime.now());
            stockItem.setStoreId(request.getStoreId());
            updateStockItemStatus(stockItem, request);
            updateStockItemEvents(stockItem, request, returnItem);
            stockItemsToAdd.add(stockItem);
        } else {
            throw new InputErrorException("Invalid Serial Details:" + returnItem.getSerialDetail());
        }
    }

    private void addStockItem(Item returnItem, final String itemNumber, final List<StockItem> stockItemsToAdd, final ReturnItemsRequest request) throws InputErrorException {
        setReferenceIfNotPresent(request);
        final var irisItem = irisServiceFacade.getStockItemByItemNumber(itemNumber);
        if (irisItem.isEmpty()) {
            log.error("Item cannot be found in Iris product catalog: {}", itemNumber);
            throw new InputErrorException("Item cannot be found in Iris product catalog:" + itemNumber);
        }

        final var stockItem = stockItemService.createStockItem(itemNumber, request.getStoreId(), irisItem.get().getItemCost());
        updateStockItemStatus(stockItem, request);
        updateStockItemEvents(stockItem, request, returnItem);
        stockItemsToAdd.add(stockItem);
    }

    private void updateStockItemStatus(final StockItem stockItem, final ReturnItemsRequest request) {
        setReferenceIfNotPresent(request);
        ItemReturnEnums.ReturnStatus returnStatus = request.getReturnStatus();

        // If returnStatus is not present in the request, check individual item
        if (returnStatus == null && request.getItems() != null && !request.getItems().isEmpty()) {
            var item = request.getItems().getFirst();
            returnStatus = item.getReturnStatus();
        }

        // Update stock item status based on the determined returnStatus
        if (returnStatus != null) {
            if (returnStatus == ItemReturnEnums.ReturnStatus.TO_BE_SENT_TO_WAREHOUSE) {
                stockItemService.updateStatus(stockItem, PENDING_SHIPMENT);
                stockItem.setLocation(LocationType.BACK_ROOM);
            } else {
                stockItemService.updateStatus(stockItem, VISITATION);
                stockItem.setLocation(LocationType.BACK_ROOM);
            }
        }
    }

    private void updateStockItemEvents(final StockItem stockItem, final ReturnItemsRequest request, final Item returnItem) {
        setReferenceIfNotPresent(request);
        if (VISITATION.equals(stockItem.getStatus())) {
            ItemReturnEnums.ReturnReason returnReason = request.getReturnReason();
            if (returnReason == null && request.getItems() != null && !request.getItems().isEmpty()) {
                returnReason = request.getItems().getFirst().getReturnReason();
            }
            if (returnReason != null) {
                stockItemService.createVisitationStockItemEvent(stockItem, ItemEventKeyType.REASON, returnReason.toString());
            }
        }
        stockItemService.createReturnStockItemEvents(stockItem, request,returnItem);
    }

    @Observed
    private Label generateLabel(final ReturnItemsRequest request) throws InternalErrorException {
        return postNordServiceFacade.getLabel(postNordServiceFacade.returnBooking(request));
    }

    public void publishUpdatedReturnItems(final DeviceReturnStatusNotification request) throws Exception {
        String reference = request.getReference();
        log.info("Reference {}", reference);

        if (reference == null) {
            if (request.getItems() != null) {
                for (ReturnItem item : request.getItems()) {
                    if (item.getReference() != null) {
                        reference = item.getReference();
                    }
                }
            }
            if (reference == null) {
                throw new IllegalArgumentException("Reference is missing in in the request");
            }
        }

        final var returnItems = returnItemsRepository.findById(reference);

        if (returnItems.isEmpty()) {
            log.error("Return items not found for reference: {}", reference);
            throw new InputErrorException("Return items not found for reference: " + reference);
        }
        final var callbackUrl = returnItems.get().getCallbackUrl();

        returnItemCallbackService.sendReturnItemCallback(request,callbackUrl); //sendReturnItemCallback(request,callbackUrl);
    }

    /**
     * If the reference is not present, set it to the root reference
     * This ensures backwards compatibility with the old API and solves SMRBO-906
     */
    private void setReferenceIfNotPresent(final ReturnItemsRequest request) {
        if (request.getReference() == null) {
            request.setReference(request.getRootReference());
        }
    }

    private void setReferenceIfNotPresentReturn(final ReturnItemsRequest request, final Item item) {
        log.info("request reference {}, item reference {}", request.getReference(), item.getReference());
        if (request.getReference() != null && item.getReference() == null) {
            item.setReference(request.getReference());
        }
    }

    public CancelReturnItemsResponse cancelReturnItemRequest(String rootReference,final String reference, String trackingId) throws InputErrorException{

        log.info(">>> cancelReturnItemRequest rootReference: {} / reference {}", rootReference, reference);
        List<ReturnItemReference> itemReferences = new ArrayList<>();
        if(null != rootReference){
            var returnItem = returnItemsRepository.findByRootReference(rootReference);
            if (returnItem == null || returnItem.isEmpty()) {
                throw new InputErrorException("Found no returnItem with rootReference " + rootReference);
            } else {

                returnItem.forEach(item -> {
                    log.info("Deleting returnItem with rootReference {}", item.getRootReference());
                    itemReferences.add(ReturnItemReference.builder().reference(item.getReference()).build());
                    returnItemsRepository.delete(item);
                });
            }
        }else{
            var returnItem =returnItemsRepository.findByReference(reference);
            if (returnItem == null) {
                throw new InputErrorException("Found no returnItem with reference " + reference);
            } else {
                log.info("Delete returnItem  with Reference {}", returnItem.getReference());

                rootReference =returnItem.getRootReference();
                itemReferences.add(ReturnItemReference.builder()
                    .reference(returnItem.getReference())
                    .build());

                returnItemsRepository.delete(returnItem);

            }

        }

        return CancelReturnItemsResponse.builder()
            .message("Return request cancelled")
            .result(Result.SUCCESS)
            .trackingId(trackingId)
            .rootReference(rootReference)
            .itemReferences(itemReferences)
            .build();

    }

    public void retryReturnCallback(@Valid List<String> returnReferenceList)  {

        for( var reference : returnReferenceList) {
           var returnItemCallbackList= returnItemCallbackRepository.findByPayloadContaining(reference);
           for( var returnItemCallback : returnItemCallbackList ) {

               try {
                   DeviceReturnStatusNotification deviceReturnStatusNotification = returnItemCallbackService.parseJson(returnItemCallback.getPayload());

                   returnItemCallbackService.invokeCallback(deviceReturnStatusNotification,returnItemCallback);
               } catch (Exception e) {
                   throw new RuntimeException("Error processing callback for reference: " + reference, e);
               }
           }

        }

    }
}
