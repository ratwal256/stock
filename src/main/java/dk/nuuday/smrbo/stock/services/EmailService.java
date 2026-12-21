package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.stock.model.EmailConstants;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final EmailConstants emailconstants;

    public void sendEmailWithAttachment(List<String> recipients, String subject, String text, File file) throws Exception {

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper =
            new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());

        helper.setFrom(emailconstants.getMailFrom());
        helper.setTo(recipients.toArray(new String[0]));
        helper.setSubject(subject);
        helper.setText(text, false);

        helper.addAttachment(file.getName(), new FileSystemResource(file));

        mailSender.send(message);
        log.info("Email sent to {}", recipients);
    }
}

