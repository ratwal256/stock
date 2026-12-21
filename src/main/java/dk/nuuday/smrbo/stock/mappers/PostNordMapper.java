package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.model.postnord.Address;
import dk.nuuday.smrbo.model.postnord.BookShipmentRequest;
import dk.nuuday.smrbo.model.postnord.BookShipmentResponse;
import dk.nuuday.smrbo.model.postnord.Contact;
import dk.nuuday.smrbo.model.postnord.PackageItem;
import dk.nuuday.smrbo.model.postnord.PostNordBookingResponse;
import dk.nuuday.smrbo.model.postnord.Receiver;
import dk.nuuday.smrbo.model.postnord.Sender;
import dk.nuuday.smrbo.stock.config.ReturnConfigProperties;
import dk.nuuday.smrbo.stock.model.returns.Label;
import dk.nuuday.smrbo.stock.model.returns.PrintOut;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class PostNordMapper {

    private final ReturnConfigProperties returnConfigProperties;

    public BookShipmentRequest mapToBookShipmentRequest(final ReturnItemsRequest request) {
        final var booking = new BookShipmentRequest();

        // The PostNord interface fails with "Shipment has multiple item"
        // if there is more than one item. Unsure why it is a list then.
        final var packageItem = new PackageItem();
        if (!request.getItems().isEmpty()) {
            packageItem.addItemsItem(mapItemToPackageItem());
        }

        booking.setBookingType(BookShipmentRequest.BookingTypeEnum.RETURN_DROP_OFF);
        booking.setPackageItems(packageItem);

        final var sender = mapToSender(request);
        final var receiver = mapToReceiver();

        booking.setSender(sender);
        booking.setReceiver(receiver);

        return booking;
    }

    private dk.nuuday.smrbo.model.postnord.Item mapItemToPackageItem() {
        final var postNordItem = new dk.nuuday.smrbo.model.postnord.Item();
        postNordItem.setItemId("0");
        return postNordItem;
    }

    private Sender mapToSender(final ReturnItemsRequest request) {
        final var sender = new Sender();
        final var contact = new Contact();
        final var address = new dk.nuuday.smrbo.model.postnord.Address();

        contact.setName(request.getCustomerName());
        contact.setEmail(request.getCustomerEmailId());
        contact.setPhoneNumber(request.getSubscriberId());

        address.setCity(request.getAddress().getCity());
        address.setCountryCode("DK");
        address.setPostalCode(request.getAddress().getPostalCode());
        address.setStreets(request.getAddress().getStreets());

        sender.setAddress(address);
        sender.setContact(contact);

        return sender;
    }

    private Receiver mapToReceiver() {
        final var receiver = new Receiver();
        final var contact = new Contact();
        final var address = new Address();

        contact.setName(returnConfigProperties.getWarehouse_1().getName());

        address.setStreets(returnConfigProperties.getWarehouse_1().getStreets());
        address.setCity(returnConfigProperties.getWarehouse_1().getCity());
        address.setPostalCode(returnConfigProperties.getWarehouse_1().getPostalCode());
        address.setCountryCode(returnConfigProperties.getWarehouse_1().getCountryCode());

        receiver.setAddress(address);
        receiver.setContact(contact);

        return receiver;
    }

    public Label mapLabel(final BookShipmentResponse bookShipmentResponse) {
        final var printouts = new ArrayList<PrintOut>();
        PostNordBookingResponse postNordBookingResponse = bookShipmentResponse.getPostNordBookingResponse();
        for (final var label : postNordBookingResponse.getLabelPrintout()) {
            printouts.add(PrintOut.builder()
                .labelFormat(label.getPrintout().getLabelFormat())
                .data(label.getPrintout().getData())
                .dataValue(label.getPrintout().getDataValue())
                .encoding(label.getPrintout().getEncoding())
                .type(label.getPrintout().getType())
                .build());
        }

        final var trackingNumber = postNordBookingResponse.getBookingResponse().getIdInformation().get(0).getIds().get(0).getValue();

        return Label.builder()
            .printouts(printouts)
            .trackingNumber(trackingNumber)
            .build();
    }
}
