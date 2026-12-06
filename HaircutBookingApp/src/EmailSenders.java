package email;

import java.util.Locale;
import java.util.Map;

/**
 * Chooses how emails are sent, from environment variables:
 *   SMTP_HOST      mail server (if unset, emails are only logged, not sent)
 *   SMTP_SECURITY  STARTTLS (default), SSL or NONE
 *   SMTP_PORT      defaults to 587 for STARTTLS, 465 for SSL, 25 for NONE
 *   SMTP_USER / SMTP_PASSWORD   login, if the server needs one
 *   SMTP_FROM      sender address (defaults to SMTP_USER)
 */
public final class EmailSenders {
    private EmailSenders() {
    }

    public static EmailSender fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    public static EmailSender fromEnvironment(Map<String, String> env) {
        String host = value(env, "SMTP_HOST");
        if (host == null) {
            return new ConsoleEmailSender();
        }

        SmtpEmailSender.Security security;
        String securityText = value(env, "SMTP_SECURITY");
        try {
            security = securityText == null
                    ? SmtpEmailSender.Security.STARTTLS
                    : SmtpEmailSender.Security.valueOf(securityText.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("SMTP_SECURITY must be STARTTLS, SSL or NONE, but was: " + securityText);
        }

        String portText = value(env, "SMTP_PORT");
        int port = portText != null ? Integer.parseInt(portText) : switch (security) {
            case SSL -> 465;
            case STARTTLS -> 587;
            case NONE -> 25;
        };

        String user = value(env, "SMTP_USER");
        String password = env.get("SMTP_PASSWORD");
        String from = value(env, "SMTP_FROM");
        if (from == null) {
            from = user;
        }
        return new SmtpEmailSender(host, port, security, user, password, from);
    }

    private static String value(Map<String, String> env, String name) {
        String v = env.get(name);
        return v == null || v.isBlank() ? null : v.trim();
    }
}
