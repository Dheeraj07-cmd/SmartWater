package com.codecrew.smartwater.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    @Value("${brevo.api.key:}")
    private String apiKey;

    @Value("${brevo.sender.email:noreply@smartwater.local}")
    private String senderEmail;

    @Value("${application.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${application.admin.notification-email:${brevo.sender.email:noreply@smartwater.local}}")
    private String adminNotificationEmail;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public EmailService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void sendAlertEmail(String toEmail, String residentName, String subject, String messageContent) {
        if (apiKey == null || apiKey.isBlank() || toEmail == null || toEmail.isBlank()) {
            logger.warn("Brevo API key or recipient email is not configured. Skipping alert email to {}", toEmail);
            return;
        }

        String safeName = (residentName != null && !residentName.isBlank()) ? residentName : "Resident";
        String safeMessage = (messageContent != null) ? messageContent : "";
        String dashboardUrl = frontendUrl.replaceAll("/+$", "") + "/dashboard";

        try {
            String htmlTemplate = """
                <div style='font-family: Arial, sans-serif; max-width: 600px; margin: auto; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden;'>
                    <div style='background-color: #e74c3c; color: white; padding: 20px; text-align: center;'>
                        <h2 style='margin: 0;'>SmartWater Usage Alert</h2>
                    </div>
                    <div style='padding: 30px; background-color: #f9f9f9; color: #333;'>
                        <h3 style='margin-top: 0;'>Hello %s,</h3>
                        <p style='font-size: 16px; line-height: 1.6;'>
                            Our monitoring system has detected an anomaly in your recent water consumption.
                        </p>
                        <div style='background-color: #fff; padding: 15px; border-left: 5px solid #e74c3c; margin: 20px 0; box-shadow: 0 2px 4px rgba(0,0,0,0.1);'>
                            <strong>Alert Details:</strong><br/>
                            <span style='color: #c0392b; font-size: 15px;'>%s</span>
                        </div>
                        <div style='font-size: 14px; line-height: 1.5; color: #555;'>
                            <strong>Recommended Actions:</strong>
                            <ul style='font-size: 14px; color: #555;'>
                                <li>Check all indoor and outdoor taps to ensure they are fully closed.</li>
                                <li>Inspect your toilets for silent running leaks.</li>
                                <li>If you recently had guests or cleaned tanks, you can mark this alert as read.</li>
                            </ul>
                        </div>
                        <div style='text-align: center; margin-top: 30px;'>
                            <a href='%s' style='background-color: #3498db; color: white; padding: 12px 25px; text-decoration: none; border-radius: 5px; font-weight: bold;'>View My Dashboard</a>
                        </div>
                    </div>
                    <div style='background-color: #2c3e50; color: #ecf0f1; text-align: center; padding: 15px; font-size: 12px;'>
                        This is an automated message from the SmartWater Platform.<br/>
                        Please do not reply to this email.
                    </div>
                </div>
                """;

            String formattedHtml = String.format(htmlTemplate, safeName, safeMessage, dashboardUrl);

            sendViaBrevo(
                    "SmartWater Admin",
                    toEmail,
                    safeName,
                    subject != null && !subject.isBlank() ? subject : "SmartWater Usage Alert",
                    formattedHtml
            );
        } catch (Exception e) {
            logger.error("Error occurred while sending alert email via Brevo: {}", e.getMessage());
        }
    }

    public void sendPasswordResetEmail(String toEmail, String residentName, String resetUrl) {
        if (apiKey == null || apiKey.isBlank() || toEmail == null || toEmail.isBlank()) {
            logger.warn("Brevo API key or recipient email is not configured. Skipping password reset email to {}", toEmail);
            return;
        }

        String safeName = (residentName != null && !residentName.isBlank()) ? residentName : "User";

        try {
            String htmlTemplate = """
                <div style='font-family: Arial, sans-serif; max-width: 600px; margin: auto; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden;'>
                    <div style='background-color: #3498db; color: white; padding: 20px; text-align: center;'>
                        <h2 style='margin: 0;'>Password Reset Request</h2>
                    </div>
                    <div style='padding: 30px; background-color: #f9f9f9; color: #333;'>
                        <h3 style='margin-top: 0;'>Hello %s,</h3>
                        <p style='font-size: 16px; line-height: 1.6;'>
                            We received a request to reset the password for your SmartWater account.
                        </p>
                        <p style='font-size: 16px; line-height: 1.6;'>
                            Click the button below to securely reset your password. This link will expire in 15 minutes.
                        </p>
                        <div style='text-align: center; margin: 35px 0;'>
                            <a href='%s' style='background-color: #3498db; color: white; padding: 14px 28px; text-decoration: none; border-radius: 5px; font-weight: bold; font-size: 16px;'>Reset My Password</a>
                        </div>
                        <p style='font-size: 14px; line-height: 1.5; color: #7f8c8d;'>
                            If you did not request a password reset, you can safely ignore this email.
                        </p>
                    </div>
                    <div style='background-color: #2c3e50; color: #ecf0f1; text-align: center; padding: 15px; font-size: 12px;'>
                        This is an automated message from the SmartWater Platform.<br/>
                        Please do not reply to this email.
                    </div>
                </div>
                """;

            String formattedHtml = String.format(htmlTemplate, safeName, resetUrl);

            sendViaBrevo(
                    "SmartWater Support",
                    toEmail,
                    safeName,
                    "SmartWater - Password Reset Request",
                    formattedHtml
            );
        } catch (Exception e) {
            logger.error("Error occurred while sending password reset email via Brevo: {}", e.getMessage());
        }
    }

    private void sendViaBrevo(String senderName, String toEmail, String toName, String subject, String htmlContent) throws Exception {
        Map<String, Object> payloadMap = Map.of(
                "sender", Map.of("name", senderName, "email", senderEmail),
                "to", List.of(Map.of("email", toEmail, "name", toName)),
                "subject", subject,
                "htmlContent", htmlContent
        );

        String jsonPayload = objectMapper.writeValueAsString(payloadMap);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 201 || response.statusCode() == 200) {
            logger.info("Email '{}' successfully sent to {}", subject, toEmail);
        } else {
            logger.error("Failed to send email to {}. Brevo responded with ({}): {}",
                    toEmail, response.statusCode(), response.body());
        }
    }

    public void sendWelcomeEmail(String toEmail, String firstName) {
        if (apiKey == null || apiKey.isBlank() || toEmail == null || toEmail.isBlank()) {
            logger.warn("Brevo API key or recipient email missing. Skipping welcome email to {}", toEmail);
            return;
        }

        String safeName = (firstName != null && !firstName.isBlank()) ? firstName : "Resident";
        String portalUrl = frontendUrl.replaceAll("/+$", "") + "/login";

        try {
            String htmlTemplate = """
                <div style='font-family: Arial, sans-serif; max-width: 600px; margin: auto; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden;'>
                    <div style='background-color: #0284c7; color: white; padding: 20px; text-align: center;'>
                        <h2 style='margin: 0;'>Welcome to SmartWater</h2>
                    </div>
                    <div style='padding: 30px; background-color: #f9f9f9; color: #333;'>
                        <h3 style='margin-top: 0;'>Hello %s,</h3>
                        <p style='font-size: 16px; line-height: 1.6;'>
                            Your SmartWater resident account has been created successfully. Once your apartment administrator assigns your flat and meter, you will be able to monitor daily usage, receive real-time leak alerts, and download monthly invoices.
                        </p>
                        <div style='text-align: center; margin: 30px 0;'>
                            <a href='%s' style='background-color: #0284c7; color: white; padding: 12px 26px; text-decoration: none; border-radius: 5px; font-weight: bold;'>Open Resident Portal</a>
                        </div>
                    </div>
                    <div style='background-color: #2c3e50; color: #ecf0f1; text-align: center; padding: 15px; font-size: 12px;'>
                        SmartWater Management Platform — Automated Welcome Notification
                    </div>
                </div>
                """;

            String formattedHtml = String.format(htmlTemplate, safeName, portalUrl);
            sendViaBrevo("SmartWater Platform", toEmail, safeName, "Welcome to SmartWater!", formattedHtml);
        } catch (Exception e) {
            logger.error("Error sending welcome email via Brevo: {}", e.getMessage());
        }
    }

    public void sendInvoiceGeneratedEmail(String toEmail, String residentName, String invoiceNumber,
                                          String flatNumber, String cycleName,
                                          String consumptionKl, String meteredCharge,
                                          String sharedAreaCharge, String totalAmount, String dueDate) {
        if (apiKey == null || apiKey.isBlank() || toEmail == null || toEmail.isBlank()) {
            logger.warn("Brevo API key or recipient email missing. Skipping invoice email for {}", invoiceNumber);
            return;
        }

        String safeName = (residentName != null && !residentName.isBlank()) ? residentName : "Resident";
        String invoicesUrl = frontendUrl.replaceAll("/+$", "") + "/resident/invoices";

        try {
            String htmlTemplate = """
                <div style='font-family: Arial, sans-serif; max-width: 600px; margin: auto; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden;'>
                    <div style='background-color: #1d4ed8; color: white; padding: 20px; text-align: center;'>
                        <h2 style='margin: 0;'>New Monthly Water Invoice Ready</h2>
                    </div>
                    <div style='padding: 30px; background-color: #f9f9f9; color: #333;'>
                        <h3 style='margin-top: 0;'>Hello %s,</h3>
                        <p style='font-size: 15px; line-height: 1.6;'>
                            Your water utility invoice for <strong>Flat %s</strong> (Cycle: <strong>%s</strong>) has been generated.
                        </p>
                        <table style='width: 100%%; border-collapse: collapse; background: #fff; margin: 20px 0;'>
                            <tr><td style='padding: 10px; border-bottom: 1px solid #eee;'>Invoice Number</td><td style='padding: 10px; border-bottom: 1px solid #eee; text-align: right;'><strong>%s</strong></td></tr>
                            <tr><td style='padding: 10px; border-bottom: 1px solid #eee;'>Consumption</td><td style='padding: 10px; border-bottom: 1px solid #eee; text-align: right;'>%s kL</td></tr>
                            <tr><td style='padding: 10px; border-bottom: 1px solid #eee;'>Metered Charge</td><td style='padding: 10px; border-bottom: 1px solid #eee; text-align: right;'>INR %s</td></tr>
                            <tr><td style='padding: 10px; border-bottom: 1px solid #eee;'>Shared Area Charge</td><td style='padding: 10px; border-bottom: 1px solid #eee; text-align: right;'>INR %s</td></tr>
                            <tr style='background-color: #eff6ff;'><td style='padding: 12px; font-weight: bold;'>Total Amount Due</td><td style='padding: 12px; text-align: right; font-weight: bold; color: #1d4ed8;'>INR %s</td></tr>
                            <tr><td style='padding: 10px;'>Due Date</td><td style='padding: 10px; text-align: right; color: #dc2626; font-weight: bold;'>%s</td></tr>
                        </table>
                        <div style='text-align: center; margin-top: 25px;'>
                            <a href='%s' style='background-color: #1d4ed8; color: white; padding: 12px 25px; text-decoration: none; border-radius: 5px; font-weight: bold;'>Download PDF Invoice</a>
                        </div>
                    </div>
                    <div style='background-color: #2c3e50; color: #ecf0f1; text-align: center; padding: 15px; font-size: 12px;'>
                        SmartWater Automated Billing Engine
                    </div>
                </div>
                """;

            String formattedHtml = String.format(
                    htmlTemplate, safeName, flatNumber, cycleName, invoiceNumber,
                    consumptionKl, meteredCharge, sharedAreaCharge, totalAmount, dueDate, invoicesUrl
            );

            sendViaBrevo(
                    "SmartWater Billing",
                    toEmail,
                    safeName,
                    "SmartWater Invoice " + invoiceNumber + " (" + cycleName + ")",
                    formattedHtml
            );
        } catch (Exception e) {
            logger.error("Error sending invoice email via Brevo: {}", e.getMessage());
        }
    }

    public void sendSupportTicketAdminEmail(Long ticketId, String residentName, String residentEmail,
                                            String issueType, String description) {
        if (apiKey == null || apiKey.isBlank() || adminNotificationEmail == null || adminNotificationEmail.isBlank()) {
            logger.warn("Brevo API key or admin email missing. Skipping ticket #{} notification.", ticketId);
            return;
        }

        String adminUrl = frontendUrl.replaceAll("/+$", "") + "/admin/support";

        try {
            String htmlTemplate = """
                <div style='font-family: Arial, sans-serif; max-width: 600px; margin: auto; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden;'>
                    <div style='background-color: #d97706; color: white; padding: 20px; text-align: center;'>
                        <h2 style='margin: 0;'>New Resident Support Ticket (#%d)</h2>
                    </div>
                    <div style='padding: 30px; background-color: #f9f9f9; color: #333;'>
                        <p><strong>Resident:</strong> %s (%s)</p>
                        <p><strong>Issue Category:</strong> %s</p>
                        <div style='background: #fff; padding: 15px; border-left: 4px solid #d97706; margin: 15px 0;'>
                            %s
                        </div>
                        <div style='text-align: center; margin-top: 25px;'>
                            <a href='%s' style='background-color: #d97706; color: white; padding: 12px 24px; text-decoration: none; border-radius: 5px; font-weight: bold;'>Open Admin Helpdesk</a>
                        </div>
                    </div>
                </div>
                """;

            String formattedHtml = String.format(
                    htmlTemplate, ticketId, residentName, residentEmail, issueType, description, adminUrl
            );

            sendViaBrevo(
                    "SmartWater Helpdesk",
                    adminNotificationEmail,
                    "Apartment Admin",
                    "New Support Ticket #" + ticketId + " [" + issueType + "]",
                    formattedHtml
            );
        } catch (Exception e) {
            logger.error("Error sending support ticket admin email via Brevo: {}", e.getMessage());
        }
    }
}