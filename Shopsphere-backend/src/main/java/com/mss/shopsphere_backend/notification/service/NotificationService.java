package com.mss.shopsphere_backend.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.mss.shopsphere_backend.outbox.entity.OutboxEvent;
import com.mss.shopsphere_backend.outbox.service.OutboxEventDispatcher;

import jakarta.mail.internet.MimeMessage;

/**
 * Outbox consumer responsible for SMTP email notifications.
 *
 * Runs strictly outside the customer checkout transaction.
 * In development, never sends real mail to arbitrary sample customer addresses:
 * only sends via SMTP when {@code shopsphere.mail.enabled=true}, {@code JavaMailSender}
 * is configured, and {@code shopsphere.mail.test-recipient} is set.
 * Otherwise safely logs the prepared notification and reports LOG_ONLY mode.
 */
@Service
public class NotificationService implements OutboxEventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final EmailTemplateService templateService;
    private final boolean mailEnabled;
    private final String fromAddress;
    private final String testRecipient;

    public NotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            EmailTemplateService templateService,
            @Value("${shopsphere.mail.enabled:false}") boolean mailEnabled,
            @Value("${shopsphere.mail.from:no-reply@shopsphere.demo}") String fromAddress,
            @Value("${shopsphere.mail.test-recipient:}") String testRecipient) {
        this.mailSenderProvider = mailSenderProvider;
        this.templateService = templateService;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
        this.testRecipient = testRecipient;
    }

    @Override
    public String consumerName() {
        return "smtp-email-notifier";
    }

    @Override
    public void dispatch(OutboxEvent event) throws Exception {
        String subject = templateService.buildSubject(event.getEventType(), event.getAggregateId());
        String html = templateService.buildHtmlBody(
            event.getEventType(), event.getAggregateId(), event.getPayload());

        JavaMailSender sender = mailSenderProvider.getIfAvailable();

        if (!mailEnabled || sender == null || testRecipient == null || testRecipient.isBlank()) {
            log.info(
                "[SMTP LOG_ONLY] Prepared notification (mailEnabled={}, senderAvailable={}, testRecipientSet={}): subject='{}', eventId={}",
                mailEnabled, sender != null, testRecipient != null && !testRecipient.isBlank(),
                subject, event.getEventId()
            );
            return;
        }

        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
        helper.setFrom(fromAddress);
        helper.setTo(testRecipient);
        helper.setSubject(subject);
        helper.setText(html, true);
        sender.send(message);

        log.info("[SMTP SENT] Delivered notification to test recipient for eventId={}, subject='{}'",
            event.getEventId(), subject);
    }
}
