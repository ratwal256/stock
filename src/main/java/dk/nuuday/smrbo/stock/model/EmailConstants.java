package dk.nuuday.smrbo.stock.model;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter
public class EmailConstants {

    @Value("${spring.mail.mail_from}")
    private String mailFrom;

    @Value("${spring.mail.mail_to}")   // Optional default recipient list
    private String mailTo;
}
