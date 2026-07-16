# Verification-code notifications

The backend delivers one-time verification codes (password reset, email verification, phone
verification) through a channel-neutral port so the delivery mechanism can change without
touching any use case. This is roadmap feature 1 (`docs/backend-roadmap.md`).

## Ports

Both ports live in `auth.application.port` and are owned by the auth use cases that consume
them (dependency inversion):

- `VerificationCodeSender.send(destination, code, purpose)` — delivers a code. The
  destination is an email address today and may be a phone number for a future SMS adapter.
  `VerificationPurpose` (in the `auth` feature root, next to the entities that store it)
  selects the message wording.
- `CodeGenerator.generate()` — produces the one-time code, kept behind an interface so flows
  and tests control randomness deterministically.

## Adapters and channel selection

Adapters live in `auth.infrastructure.notification`. The active sender is chosen by the
`notification.channel` property:

| Channel | Adapter | Behavior |
|---------|---------|----------|
| `log` (default) | `LoggingCodeSender` | Writes the code to the application log. **Development only** — the production configuration validator fails startup when this channel is active under the `prod` profile. |
| `smtp` | `SmtpCodeSender` | Emails the code using Spring Mail. Requires `spring.mail.*` connection properties and a non-blank `notification.from`; the adapter fails startup fast when the sender address is missing. Mail-server failures surface as HTTP 503 without leaking server details. |

`SecureRandomCodeGenerator` implements `CodeGenerator` with a `SecureRandom`-backed numeric
code of `notification.code-length` digits (4–10, default 6).

## Configuration

```yaml
notification:
  channel: ${NOTIFICATION_CHANNEL:log}
  from: ${NOTIFICATION_FROM:}
  code-length: ${NOTIFICATION_CODE_LENGTH:6}
```

SMTP connection settings use standard Spring Boot properties, e.g.:

```yaml
spring:
  mail:
    host: smtp.example.com
    port: 587
    username: ...
    password: ...
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true
```

If `notification.channel=smtp` is set without `spring.mail.host` or `notification.from`,
the SMTP adapter fails startup immediately. Docker Compose maps the corresponding
`SPRING_MAIL_*` environment variables and disables the optional mail-server health probe
by default so log-mode development remains healthy. Set
`MANAGEMENT_HEALTH_MAIL_ENABLED=true` after valid SMTP credentials are configured.

## Adding a delivery channel (e.g. SMS)

1. Implement `VerificationCodeSender` in `auth.infrastructure.notification` (an SMS gateway
   adapter is the expected next channel; email delivery from Syria is unreliable).
2. Guard it with `@ConditionalOnProperty(name = "notification.channel", havingValue = "sms")`.
3. Translate provider failures into `ApplicationException(SERVICE_UNAVAILABLE, ...)` with a
   client-safe message.
4. Add adapter unit tests and extend this document.

No use case changes are required — that is the point of the port (open/closed principle).

## Testing

- `SecureRandomCodeGeneratorTests`, `LoggingCodeSenderTests`, `SmtpCodeSenderTests` cover the
  adapters.
- `support/RecordingCodeSender` is the fake used by password reset and email verification
  integration tests to assert deliveries without real I/O.
- `ContactVerificationServiceTests` covers issue, resend, confirmation, expiry, and attempts.
