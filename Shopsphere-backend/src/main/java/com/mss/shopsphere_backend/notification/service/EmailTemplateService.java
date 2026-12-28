package com.mss.shopsphere_backend.notification.service;

import org.springframework.stereotype.Service;

/**
 * Reusable HTML and plain-text email templates for ShopSphere notifications.
 */
@Service
public class EmailTemplateService {

    public String buildSubject(String eventType, String aggregateId) {
        return switch (eventType) {
            case "ORDER_CREATED" -> "ShopSphere — Order Confirmation (#" + aggregateId + ")";
            case "ORDER_STATUS_UPDATED" -> "ShopSphere — Order Status Update (#" + aggregateId + ")";
            case "VENDOR_ORDER_STATUS_UPDATED" -> "ShopSphere — Vendor Order Update (#" + aggregateId + ")";
            default -> "ShopSphere Notification — " + eventType;
        };
    }

    public String buildHtmlBody(String eventType, String aggregateId, String payloadJson) {
        String title = switch (eventType) {
            case "ORDER_CREATED" -> "Thank you for your order!";
            case "ORDER_STATUS_UPDATED" -> "Your order status has been updated";
            case "VENDOR_ORDER_STATUS_UPDATED" -> "Vendor fulfillment update";
            default -> "ShopSphere Event Notification";
        };

        return """
            <!DOCTYPE html>
            <html>
            <body style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;color:#0f172a;">
              <div style="max-width:560px;margin:0 auto;background:#fff;border:1px solid #e2e8f0;border-radius:12px;padding:24px;">
                <h2 style="margin:0 0 8px;color:#2563eb;">ShopSphere</h2>
                <h3 style="margin:0 0 12px;">%s</h3>
                <p style="font-size:14px;color:#334155;">Reference ID: <strong>#%s</strong></p>
                <pre style="background:#f1f5f9;padding:12px;border-radius:8px;font-size:12px;overflow-x:auto;">%s</pre>
                <p style="font-size:12px;color:#64748b;margin-top:20px;">
                  This notification was delivered asynchronously via the ShopSphere Transactional Outbox.
                </p>
              </div>
            </body>
            </html>
            """.formatted(title, escapeHtml(aggregateId), escapeHtml(payloadJson));
    }

    public String buildPasswordResetOtpHtml(String otp, int expiryMinutes) {
        return """
            <!DOCTYPE html>
            <html>
            <body style="font-family:Segoe UI,Arial,sans-serif;background:#f8fafc;padding:24px;color:#0f172a;">
              <div style="max-width:520px;margin:0 auto;background:#fff;border:1px solid #e2e8f0;border-radius:12px;padding:24px;">
                <h2 style="margin:0 0 8px;color:#2563eb;">ShopSphere</h2>
                <h3 style="margin:0 0 12px;">Password Reset Verification Code</h3>
                <p style="font-size:14px;color:#334155;">Use the one-time code below to reset your password:</p>
                <div style="font-size:28px;font-weight:700;letter-spacing:6px;background:#f1f5f9;padding:16px;text-align:center;border-radius:8px;margin:16px 0;">
                  %s
                </div>
                <p style="font-size:13px;color:#475569;">This code expires in <strong>%d minutes</strong>. Do not share it with anyone.</p>
                <p style="font-size:12px;color:#64748b;margin-top:16px;">If you did not request a password reset, you can safely ignore this email.</p>
              </div>
            </body>
            </html>
            """.formatted(escapeHtml(otp), expiryMinutes);
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
