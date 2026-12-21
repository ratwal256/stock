package dk.nuuday.smrbo.stock.services.facade;

import dk.nuuday.smrbo.model.postnord.BookShipmentResponse;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.postnord.PostNordApi;
import dk.nuuday.smrbo.stock.mappers.PostNordMapper;
import dk.nuuday.smrbo.stock.model.returns.Label;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpServerErrorException;

@Service
@Slf4j
@RequiredArgsConstructor
public class PostNordServiceFacade {

    private final PostNordApi postNordApi;
    private final PostNordMapper postNordMapper;

    public BookShipmentResponse returnBooking(final ReturnItemsRequest request) throws InternalErrorException {

        final var booking = postNordMapper.mapToBookShipmentRequest(request);

        try {
            return postNordApi.bookShipment(booking);
        } catch (HttpServerErrorException e) {
            log.error("Error booking shipment", e);
            throw new InternalErrorException("Internal error booking shipment at Postnord");
        }
    }

    public Label getLabel(final BookShipmentResponse bookShipmentResponse) {
        return postNordMapper.mapLabel(bookShipmentResponse);
    }
}
