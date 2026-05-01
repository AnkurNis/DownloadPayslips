package com.payslip.service;

import com.payslip.dto.BulkEmailRequest;
import com.payslip.dto.PayslipRequest;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Sends payslip PDFs as email attachments.
 *
 * Yahoo-specific fixes:
 *
 * 1. FRESH SENDER PER BATCH
 *    Instead of reusing Spring's JavaMailSender bean (which pools the SMTP
 *    connection), we create a brand-new JavaMailSenderImpl every N emails.
 *    This forces a completely new TCP connection + fresh Yahoo auth handshake,
 *    bypassing the per-session limit (~10-15 emails) that causes auth failures.
 *
 * 2. DELAY BETWEEN EMAILS
 *    Configurable pause between sends to stay under Yahoo's per-minute rate limit.
 *
 * 3. PAUSE ON RECONNECT
 *    Extra pause when creating a new sender to let Yahoo's session tracking reset.
 *
 * 4. SSE FLUSH
 *    Each event is pushed to browser immediately — no buffering.
 */
@Slf4j
@Service
public class EmailService {

    private final PayslipService payslipService;

    @Value("${spring.mail.host}")
    private String mailHost;

    @Value("${spring.mail.port}")
    private int mailPort;

    @Value("${spring.mail.username}")
    private String mailUsername;

    @Value("${spring.mail.password}")
    private String mailPassword;

    @Value("${spring.mail.properties.mail.smtp.ssl.enable:false}")
    private boolean sslEnable;

    @Value("${spring.mail.properties.mail.smtp.starttls.enable:false}")
    private boolean starttlsEnable;

    @Value("${app.mail.sender-name:Niscom Payroll}")
    private String senderName;

    @Value("${app.mail.delay-ms:1500}")
    private long delayMs;

    @Value("${app.mail.reconnect-every:8}")
    private int reconnectEvery;

    @Value("${app.mail.reconnect-pause-ms:5000}")
    private long reconnectPauseMs;

    public EmailService(PayslipService payslipService) {
        this.payslipService = payslipService;
    }

    public record EmailResult(int sent, int skipped, int failed, List<String> errors) {}

    public EmailResult sendBulkPayslips(BulkEmailRequest req, SseEmitter emitter) {
        int sent = 0, skipped = 0, failed = 0;
        List<String> errors = new ArrayList<>();

        String cleanFrom = clean(mailUsername);
        if (cleanFrom.isEmpty()) {
            log.error("MAIL_USERNAME not configured");
            sendEvent(emitter, "done", "sent:0,skipped:0,failed:" + req.getEmployees().size());
            emitter.complete();
            return new EmailResult(0, 0, req.getEmployees().size(),
                    List.of("MAIL_USERNAME not configured"));
        }

        List<PayslipRequest> employees = req.getEmployees();
        log.info("Starting email batch — {} employees, delay={}ms, reconnect every {} emails",
                employees.size(), delayMs, reconnectEvery);

        // Create first fresh sender
        JavaMailSenderImpl sender = createFreshSender();
        int sentInSession = 0;

        for (int i = 0; i < employees.size(); i++) {
            PayslipRequest emp = employees.get(i);

            // Inject company info
            emp.setCompanyName(req.getCompanyName());
            emp.setCompanyAddress(req.getCompanyAddress());
            emp.setCompanyEmail(req.getCompanyEmail());
            emp.setCompanyPhone(req.getCompanyPhone());
            emp.setCompanyWebsite(req.getCompanyWebsite());
            emp.setPayMonth(req.getPayMonth());
            emp.setPayYear(req.getPayYear());

            String toEmail = clean(emp.getEmail());

            // Skip — no email address
            if (toEmail.isEmpty()) {
                log.info("[{}/{}] Skipped {} — no email", i + 1, employees.size(), emp.getName());
                sendEvent(emitter, "skipped", i + ":" + emp.getName());
                skipped++;
                continue;
            }

            // Reconnect — create a brand new sender every N emails
            // This is the key fix for Yahoo's per-session limit
            if (sentInSession > 0 && sentInSession % reconnectEvery == 0) {
                log.info("[{}/{}] Reconnecting SMTP — {} emails sent in this session, pausing {}ms",
                        i + 1, employees.size(), sentInSession, reconnectPauseMs);
                try {
                    Thread.sleep(reconnectPauseMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
                // Create completely fresh sender — new TCP connection, new auth
                sender = createFreshSender();
                sentInSession = 0;
                log.info("New SMTP session created");
            }

            try {
                byte[] pdf = payslipService.generateSingle(emp);

                MimeMessage message = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(new InternetAddress(cleanFrom, senderName, "UTF-8"));
                helper.setTo(new InternetAddress(toEmail));
                helper.setSubject("Salary Slip — " + req.getPayMonth()
                        + " " + req.getPayYear() + " | " + req.getCompanyName());
                helper.setText(buildBody(emp.getName(), req.getPayMonth(),
                        req.getPayYear(), req.getCompanyName()), true);

                String safeId   = sanitize(emp.getEmpId());
                String safeName = sanitize(emp.getName());
                String prefix   = safeId.isEmpty() ? safeName : safeId + "_" + safeName;
                helper.addAttachment(
                        prefix + "_Payslip_" + req.getPayMonth() + "_" + req.getPayYear() + ".pdf",
                        new ByteArrayResource(pdf), "application/pdf");

                sender.send(message);
                sentInSession++;

                log.info("[{}/{}] ✅ Sent → {} ({})", i + 1, employees.size(), emp.getName(), toEmail);
                sendEvent(emitter, "sent", i + ":" + emp.getName());
                sent++;

                // Delay between emails — stay under Yahoo's rate limit
                if (delayMs > 0 && i < employees.size() - 1) {
                    Thread.sleep(delayMs);
                }

            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                log.warn("Interrupted at index {}", i);
                // Mark remaining as failed
                for (int j = i; j < employees.size(); j++) {
                    PayslipRequest remaining = employees.get(j);
                    if (remaining.getEmail() != null && !remaining.getEmail().isBlank()) {
                        sendEvent(emitter, "failed", j + ":" + remaining.getName());
                        failed++;
                    }
                }
                break;

            } catch (Exception e) {
                log.error("[{}/{}] ❌ Failed {} ({}): {}",
                        i + 1, employees.size(), emp.getName(), toEmail, e.getMessage());
                errors.add(emp.getName() + " <" + toEmail + ">: " + e.getMessage());
                sendEvent(emitter, "failed", i + ":" + emp.getName());
                failed++;

                // If it looks like a session/auth error, force reconnect immediately
                String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
                if (msg.contains("auth") || msg.contains("connect")
                        || msg.contains("timeout") || msg.contains("421")
                        || msg.contains("550")) {
                    log.warn("Session error detected — forcing immediate reconnect");
                    try { Thread.sleep(3000); } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt(); break;
                    }
                    sender = createFreshSender();
                    sentInSession = 0;
                }
            }
        }

        String summary = "sent:" + sent + ",skipped:" + skipped + ",failed:" + failed;
        sendEvent(emitter, "done", summary);
        emitter.complete();
        log.info("Email job complete — sent={}, skipped={}, failed={}", sent, skipped, failed);
        return new EmailResult(sent, skipped, failed, errors);
    }

    // ── Creates a completely fresh JavaMailSenderImpl ─────────────────────────
    // This is the key fix — each call creates a new object with no connection
    // pool state, forcing Yahoo to start a fresh auth session.

    private JavaMailSenderImpl createFreshSender() {
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(mailHost);
        s.setPort(mailPort);
        s.setUsername(mailUsername);
        s.setPassword(mailPassword);
        s.setDefaultEncoding("UTF-8");

        Properties props = s.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", String.valueOf(sslEnable));
        props.put("mail.smtp.starttls.enable", String.valueOf(starttlsEnable));
        props.put("mail.smtp.starttls.required", String.valueOf(starttlsEnable));
        props.put("mail.smtp.ssl.trust", mailHost);
        props.put("mail.smtp.connectiontimeout", "15000");
        props.put("mail.smtp.timeout", "15000");
        props.put("mail.smtp.writetimeout", "15000");
        // Force new connection — disable connection pooling
        props.put("mail.smtp.connectionpoolsize", "1");
        props.put("mail.smtp.ehlo", "true");

        log.debug("Fresh JavaMailSenderImpl created for host: {}", mailHost);
        return s;
    }

    // ── SSE ───────────────────────────────────────────────────────────────────

    private void sendEvent(SseEmitter emitter, String name, String data) {
        try {
            emitter.send(
                SseEmitter.event()
                    .name(name)
                    .data(data)
                    .reconnectTime(0)
            );
        } catch (IOException e) {
            log.warn("SSE write failed: {}", e.getMessage());
        }
    }

    // ── Email body ────────────────────────────────────────────────────────────

    private String buildBody(String name, String month, String year, String company) {
        return """
            <div style="font-family:Arial,sans-serif;max-width:600px;color:#1a1a2e;">
              <div style="background:#002060;padding:20px;border-radius:8px 8px 0 0;">
                <h2 style="color:#fff;margin:0;font-size:18px;">%s</h2>
                <p style="color:#b4cff5;margin:4px 0 0;font-size:13px;">
                  Salary Slip — %s %s
                </p>
              </div>
              <div style="background:#f8faff;padding:24px;border:1px solid #dce8fb;
                          border-top:none;border-radius:0 0 8px 8px;">
                <p style="margin:0 0 12px;">Dear <strong>%s</strong>,</p>
                <p style="margin:0 0 12px;">
                  Please find your salary slip for <strong>%s %s</strong> attached.
                </p>
                <p style="margin:0 0 12px;">
                  For any queries, please contact the HR department.
                </p>
                <p style="margin:0;color:#6b7280;font-size:12px;">
                  This is an auto-generated email. Please do not reply.
                </p>
              </div>
            </div>
            """.formatted(company, month, year, name, month, year);
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("[\\p{Cntrl}\\p{Z}]", "").trim();
    }

    private String sanitize(String s) {
        if (s == null || s.isBlank()) return "";
        return s.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }
}
