# Notification Agent

Kotlin microservice providing notification capabilities via MCP.

## Features

- Email notifications (simulated)
- Slack messages (simulated)
- SMS notifications (simulated)
- Notification history tracking
- MCP-compliant tool interface

## Available Tools

### `send_email`
Send an email notification.

**Parameters:**
- `to` (string): Recipient email address
- `subject` (string): Email subject
- `body` (string): Email body

**Example:**
```json
{
  "to": "user@example.com",
  "subject": "Welcome!",
  "body": "Thank you for signing up."
}
```

**Returns:**
```json
{
  "success": true,
  "notification": {
    "id": "email-1",
    "type": "email",
    "recipient": "user@example.com",
    "timestamp": "2025-11-18T10:30:00",
    "status": "sent"
  }
}
```

### `send_slack`
Send a Slack message.

**Parameters:**
- `channel` (string): Slack channel
- `message` (string): Message content

**Example:**
```json
{
  "channel": "#general",
  "message": "Deployment completed successfully!"
}
```

### `send_sms`
Send an SMS notification.

**Parameters:**
- `to` (string): Phone number
- `message` (string): SMS message

**Example:**
```json
{
  "to": "+1234567890",
  "message": "Your verification code is 123456"
}
```

### `get_history`
Get notification history.

**Parameters:**
- `limit` (integer, optional): Number of notifications to retrieve (default: 10)

**Returns:**
```json
{
  "success": true,
  "notifications": [...],
  "count": 5
}
```

## Notes

This is a demonstration service. In production:
- Integrate with real email providers (SendGrid, AWS SES)
- Use actual Slack API
- Connect to SMS gateways (Twilio, AWS SNS)

## Development

### Build
```bash
./gradlew build
```

### Run
```bash
./gradlew run
```

### Test
```bash
curl http://localhost:8003/health
```
