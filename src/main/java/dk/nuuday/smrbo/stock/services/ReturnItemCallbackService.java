package dk.nuuday.smrbo.stock.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.nuuday.smrbo.events.stock.DeviceReturnStatusNotification;
import dk.nuuday.smrbo.platform.authentication.TokenProviderService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.stock.entities.ReturnItemCallback;
import dk.nuuday.smrbo.stock.repositories.ReturnItemCallbackRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReturnItemCallbackService {

    private final TokenProviderService tokenProviderService;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final ReturnItemCallbackRepository returnItemCallbackRepository;

    @Async("returnCallbackSenderPool")
    public void sendReturnItemCallback(@NotNull final DeviceReturnStatusNotification request, String callbackUrl) throws InputErrorException {

        String payload = toJson(request);
        ReturnItemCallback returnItemCallback = ReturnItemCallback.builder()
            .callbackUrl(callbackUrl)
            .payload(payload)
            .retryCount(0)
            .build();
        returnItemCallbackRepository.save(returnItemCallback);

        invokeCallback(request, returnItemCallback);
    }

    public void invokeCallback(@NotNull DeviceReturnStatusNotification returnStatusNotification, @NotNull ReturnItemCallback returnItemCallback) {

        try {

            var headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(List.of(MediaType.ALL));

            final var callbackUrl = returnItemCallback.getCallbackUrl();

            var token = tokenProviderService.getBearerTokenForUrl(callbackUrl);
            token.ifPresent(headers::setBearerAuth);

            token.ifPresent(s -> log.info("Using the token {} for callback to {}", s, callbackUrl));

            log.info("Sending callback to {} containing update {}", callbackUrl, returnStatusNotification);
            final var callbackResult = restTemplate.exchange(callbackUrl, HttpMethod.POST, new HttpEntity<>(returnStatusNotification, headers), String.class);
            log.info("Response from callback url: {}", callbackResult);

            if (callbackResult.getStatusCode().equals(HttpStatus.OK)) {
                log.info("Callback success: {}", callbackResult.getBody());
                returnItemCallbackRepository.deleteById(returnItemCallback.getId());
            } else {
                log.info("Callback failed - " + callbackResult.getStatusCode());
                updateCallbackConfirmation(returnItemCallback);
            }
        } catch (Exception e) {
            log.info("Callback failed - " + e.getMessage());
            updateCallbackConfirmation(returnItemCallback);
        }
    }

    private void updateCallbackConfirmation(final ReturnItemCallback returnItemCallback) {
        var callbackOptional = returnItemCallbackRepository.findById(returnItemCallback.getId());
        if (callbackOptional.isPresent()) {
            final var callback = callbackOptional.get();
            final int retryCount = callback.getRetryCount() + 1;
            callback.setRetryCount(retryCount);
            returnItemCallbackRepository.save(callback);
            log.info("Retry count changed to {} for callback request {}", retryCount, callback.getId());
        }
    }

    @Scheduled(fixedDelayString = "10000")
    public void retry() {

        for (final var returnItemCallback : returnItemCallbackRepository.findByRetryCountAndLastModifiedAt()) {
            try {
                invokeCallback(parseJson(returnItemCallback.getPayload()), returnItemCallback);
            } catch (InputErrorException e) {
                log.info("Retry failed - " + e.getMessage());
            }
        }
    }


    public DeviceReturnStatusNotification parseJson(final String json) throws InputErrorException {
        try {
            return objectMapper.readValue(json, DeviceReturnStatusNotification.class);
        } catch (Exception e) {
            throw new InputErrorException("Error while parsing event payload");
        }
    }

    private String toJson(final Object object) throws InputErrorException {
        try {
            return object == null ? null : objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            throw new InputErrorException("Problem with object mapper");
        }
    }
}
