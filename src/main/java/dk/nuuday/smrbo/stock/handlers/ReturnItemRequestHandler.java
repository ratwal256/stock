package dk.nuuday.smrbo.stock.handlers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.mappers.ReturnItemsMapper;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsResponse;
import dk.nuuday.smrbo.stock.repositories.ReturnItemsRepository;
import dk.nuuday.smrbo.stock.services.ReservationService;
import dk.nuuday.smrbo.stock.services.ReturnItemService;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReturnItemRequestHandler {

    private final ReturnItemService itemReturnService;
    private final ReservationService reservationService;
    private final ReturnItemsRepository returnItemsRepository;
    private final ReturnItemsMapper returnItemsMapper;

    @Observed
    public ReturnItemsResponse returnItemHandler(final ReturnItemsRequest request) throws InputErrorException, InternalErrorException {
        if (request.getReturnReason() != null && request.getReturnReason() == ItemReturnEnums.ReturnReason.IMEI_ERROR) {
            for (var item : request.getItems()) {
                setReferenceIfNotPresentReturn(request, item);
                final var returnItem = returnItemsRepository.findById(request.getReference());
                if (returnItem.isPresent()) {
                    log.warn("Return item already exists for item reference: {}", item.getReference());
                    return ReturnItemsResponse.builder()
                        .result(Result.INPUT_ERROR)
                        .message("Return item already exists for one or more items")
                        .build();
                }


                returnItemsRepository.save(returnItemsMapper.mapItemToReturnItemPost(request,item));
                reservationService.cancelReservation(null, item.getQuoteItemReference(), null);
                return ReturnItemsResponse.builder()
                    .result(Result.SUCCESS)
                    .message("Items Returned Successful")
                    .build();
            }
        }

        if (Objects.requireNonNull(request.getReturnType()) == ItemReturnEnums.ReturnType.STORE_RETURN) {
            return itemReturnService.returnViaStore(request);
        } else if (Objects.requireNonNull(request.getReturnType()) == ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE) {
            return itemReturnService.returnViaPost(request);
        } else {
            log.error("Invalid input, EquipmentType not supported:{}", request.getEquipmentType());
            throw new InputErrorException("Invalid input, EquipmentType not supported: " + request.getEquipmentType());
        }
    }
        private void setReferenceIfNotPresentReturn(final ReturnItemsRequest request, final Item item) {
            if (request.getReference() != null) {
                request.setReference(request.getReference());
            }else if (item.getReference() != null) {
                request.setReference(item.getReference());
            }
        }
}
