package com.societystaff.messaging;

import com.societystaff.config.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Sends SMS through Twilio (TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, TWILIO_FROM). Without them it runs
 * in demo mode: nothing is sent and the admin sees the message on screen to pass on.
 */
@Service
@Slf4j
public class SmsService {

    private final String sid;
    private final String token;
    private final String fromNumber;
    private final String countryCode;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public SmsService(@Value("${app.sms.twilio.account-sid:}") String sid,
                      @Value("${app.sms.twilio.auth-token:}") String token,
                      @Value("${app.sms.twilio.from:}") String fromNumber,
                      @Value("${app.sms.country-code:+91}") String countryCode) {
        this.sid = sid.trim();
        this.token = token.trim();
        this.fromNumber = fromNumber.trim();
        this.countryCode = countryCode.trim();
    }

    public boolean enabled() {
        return !sid.isEmpty() && !token.isEmpty() && !fromNumber.isEmpty();
    }

    /** @param phone 10-digit number. @return true if sent, false in demo mode. */
    public boolean send(String phone, String text) {
        if (!enabled()) {
            log.info("[demo sms] to={}", phone);
            return false;
        }
        try {
            String form = "To=" + enc(countryCode + phone) + "&From=" + enc(fromNumber) + "&Body=" + enc(text);
            String auth = Base64.getEncoder().encodeToString((sid + ":" + token).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + enc(sid) + "/Messages.json"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                throw new IllegalStateException("Twilio answered " + res.statusCode() + ": " + res.body());
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed();
        } catch (Exception e) {
            log.warn("SMS to {} failed: {}", phone, e.getMessage());
            throw failed();
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static ApiException failed() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "We couldn't send the SMS right now. Please try again in a minute.");
    }
}
