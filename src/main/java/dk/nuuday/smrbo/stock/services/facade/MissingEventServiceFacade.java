package dk.nuuday.smrbo.stock.services.facade;


import dk.nuuday.smrbo.model.accounting.MissingStockItemEvent;
import dk.nuuday.smrbo.model.accounting.MissingStockItemEventList;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.accounting.MissingEventControllerApi;



import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpServerErrorException;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class MissingEventServiceFacade {

    private final  MissingEventControllerApi missingEventControllerApi;


    public List<String> insertMissingEvent(final List<MissingStockItemEvent> missingStockItemEvents) throws InternalErrorException {

        try {
            MissingStockItemEventList missingStockItemEventList = new MissingStockItemEventList();
            missingStockItemEventList.setMissingStockItemEvent(missingStockItemEvents);
            return  missingEventControllerApi.insertMissingStockReportingEvent(missingStockItemEventList);
        } catch (HttpServerErrorException e) {
            log.error("Error while calling missing event", e);
            throw new InternalErrorException("Internal error missing event at accounting");
        }
    }


}
