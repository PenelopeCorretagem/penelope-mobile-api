# Penelope Mobile API - Notifications Module Contract

**Base URL**: `/api/v1` (configured via `server.servlet.context-path`)

**Authentication**: JWT Bearer Token via `Authorization: Bearer <token>` header

**Content-Type**: `application/json`

---

## Table of Contents

1. [Device Tokens](#1-device-tokens)
2. [Notifications Inbox](#2-notifications-inbox)
3. [Notification Preferences](#3-notification-preferences)
4. [Error Responses](#4-error-responses)
5. [Data Models](#5-data-models)
6. [Push Notification Payload](#6-push-notification-payload)
7. [Deep Links](#7-deep-links)
8. [Scheduling Configuration](#8-scheduling-configuration)

---

## 1. Device Tokens

Manage Expo push tokens for the authenticated user.

### 1.1 Register Device Token

Register or update a push token for the current user's device.

**Endpoint**: `POST /v1/devices`

**Headers**: `Authorization: Bearer <jwt>`, `Content-Type: application/json`

**Request Body**:
```json
{
  "expoPushToken": "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]",
  "platform": "IOS"
}
```

**Field Details**:
| Field | Type | Required | Description |
|-------|------|----------|-------------|
| expoPushToken | string | Yes | Expo push token from `expo-notifications` |
| platform | string | Yes | Device platform: `IOS` or `ANDROID` |

**Response**: `204 No Content`

**cURL Example**:
```bash
curl -X POST "https://api.penelope.com/v1/devices" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIs..." \
  -H "Content-Type: application/json" \
  -d '{"expoPushToken":"ExponentPushToken[abc123]","platform":"IOS"}'
```

---

### 1.2 Unregister Device Token

Remove a push token (e.g., on logout or token revocation).

**Endpoint**: `DELETE /v1/devices/{token}`

**Headers**: `Authorization: Bearer <jwt>`

**Path Parameter**: `token` - URL-encoded Expo push token

**Response**: `204 No Content`

**cURL Example**:
```bash
curl -X DELETE "https://api.penelope.com/v1/devices/ExponentPushToken%5Babc123%5D" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIs..."
```

---

### 1.3 List Device Tokens

Get all registered push tokens for the authenticated user.

**Endpoint**: `GET /v1/devices`

**Headers**: `Authorization: Bearer <jwt>`

**Response**: `200 OK`

```json
[
  {
    "expoPushToken": "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]",
    "platform": "IOS",
    "active": true,
    "lastSeenAt": "2026-01-15T10:30:00Z"
  },
  {
    "expoPushToken": "ExponentPushToken[yyyyyyyyyyyyyyyyyyyyyy]",
    "platform": "ANDROID",
    "active": false,
    "lastSeenAt": "2026-01-10T08:15:00Z"
  }
]
```

**Field Details**:
| Field | Type | Description |
|-------|------|-------------|
| expoPushToken | string | Expo push token |
| platform | string | `IOS` or `ANDROID` |
| active | boolean | Whether token is active (not unregistered) |
| lastSeenAt | ISO 8601 | Last time token was used/updated |

---

## 2. Notifications Inbox

User's notification history with pagination and read status management.

### 2.1 List Notifications (Paginated)

Get paginated list of notifications, newest first.

**Endpoint**: `GET /v1/users/me/notifications`

**Headers**: `Authorization: Bearer <jwt>`

**Query Parameters**:
| Parameter | Type | Default | Min | Max | Description |
|-----------|------|---------|-----|-----|-------------|
| page | integer | 0 | 0 | - | Page number (0-indexed) |
| size | integer | 20 | 1 | 100 | Items per page |

**Response**: `200 OK`

```json
{
  "content": [
    {
      "id": 123,
      "type": "NEW_PROPERTY",
      "title": "Novo imóvel disponível! 🏠",
      "body": "Novo imóvel em São Paulo!",
      "advertisementId": 456,
      "deepLink": "penelope://imoveis/detalhes-imovel/456",
      "pushStatus": "SENT",
      "createdAt": "2026-01-15T10:30:00Z",
      "readAt": "2026-01-15T11:00:00Z"
    },
    {
      "id": 122,
      "type": "WELCOME",
      "title": "Bem-vindo ao Penelope! 👋",
      "body": "Oi, João! Estamos felizes em te ter por aqui. Comece explorando imóveis incríveis.",
      "advertisementId": null,
      "deepLink": null,
      "pushStatus": "SENT",
      "createdAt": "2026-01-14T09:00:00Z",
      "readAt": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 42,
  "totalPages": 3,
  "first": true,
  "last": false
}
```

**Page Response Fields**:
| Field | Type | Description |
|-------|------|-------------|
| content | array | Array of notification objects |
| page | integer | Current page number |
| size | integer | Page size |
| totalElements | long | Total notifications count |
| totalPages | integer | Total pages |
| first | boolean | Is first page |
| last | boolean | Is last page |

---

### 2.2 Get Unread Count

Get count of unread notifications for badge display.

**Endpoint**: `GET /v1/users/me/notifications/unread-count`

**Headers**: `Authorization: Bearer <jwt>`

**Response**: `200 OK`

```json
{
  "count": 5
}
```

---

### 2.3 Mark Notification as Read

Mark a single notification as read.

**Endpoint**: `PATCH /v1/users/me/notifications/{notificationId}/read`

**Headers**: `Authorization: Bearer <jwt>`

**Path Parameter**: `notificationId` - Notification ID

**Response**: `204 No Content`

**Errors**: `404` if notification not found or doesn't belong to user

---

### 2.4 Delete Notification

Soft-delete a notification from the authenticated user's inbox.

**Endpoint**: `DELETE /v1/users/me/notifications/{notificationId}`

**Headers**: `Authorization: Bearer <jwt>`

**Path Parameter**: `notificationId` - Notification ID

**Response**: `204 No Content`

**Errors**: `404` if notification not found or doesn't belong to user

---

### 2.5 Mark All as Read

Mark all user's notifications as read.

**Endpoint**: `PATCH /v1/users/me/notifications/read-all`

**Headers**: `Authorization: Bearer <jwt>`

**Response**: `204 No Content`

---

## 3. Notification Preferences

Manage user's notification preferences.

### 3.1 Get Preferences

Get current notification preferences for the authenticated user.

**Endpoint**: `GET /v1/users/me/notifications/preferences`

**Headers**: `Authorization: Bearer <jwt>`

**Response**: `200 OK`

```json
{
  "pushEnabled": true,
  "newPropertiesEnabled": true,
  "suggestionsEnabled": true
}
```

**Default Values** (if never set):
- `pushEnabled`: `true`
- `newPropertiesEnabled`: `true`
- `suggestionsEnabled`: `true`

---

### 3.2 Update Preferences

Update notification preferences.

**Endpoint**: `PUT /v1/users/me/notifications/preferences`

**Headers**: `Authorization: Bearer <jwt>`, `Content-Type: application/json`

**Request Body**:
```json
{
  "pushEnabled": true,
  "newPropertiesEnabled": false,
  "suggestionsEnabled": true
}
```

**Field Details**:
| Field | Type | Required | Description |
|-------|------|----------|-------------|
| pushEnabled | boolean | Yes | Master toggle for all push notifications |
| newPropertiesEnabled | boolean | Yes | Enable/disable NEW_PROPERTY push notifications |
| suggestionsEnabled | boolean | Yes | Enable/disable SUGGESTION push notifications |

**Response**: `200 OK` (returns updated preferences)

```json
{
  "pushEnabled": true,
  "newPropertiesEnabled": false,
  "suggestionsEnabled": true
}
```

**Behavior**:
- If `pushEnabled=false`, ALL push notifications are skipped (status = `SKIPPED`)
- If `pushEnabled=true` but `newPropertiesEnabled=false`, NEW_PROPERTY notifications are created with `pushStatus=SKIPPED`
- WELCOME notifications only respect `pushEnabled` (no separate toggle)

---

## 4. Error Responses

All errors follow a standardized format:

```json
{
  "timestamp": "2026-01-15T10:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "expoPushToken: must not be blank",
  "path": "/v1/devices"
}
```

### Common HTTP Status Codes

| Code | Scenario |
|------|----------|
| 200 | Success (GET, PUT) |
| 204 | Success (POST, DELETE, PATCH) |
| 400 | Validation error (invalid request body) |
| 401 | Missing or invalid JWT |
| 403 | Access denied (not applicable in this module) |
| 404 | Resource not found (notification, token) |
| 500 | Internal server error |

### Domain Error Codes

| Code | HTTP | Description |
|------|------|-------------|
| `AUTH_401` | 401 | Invalid/expired token |
| `USER_404` | 404 | User not found |
| `NOTIFICATION_404` | 404 | Notification not found or not owned by user |
| `VALIDATION_ERROR` | 400 | Request validation failed |

---

## 5. Data Models

### Notification Types

| Type | Trigger | Deep Link | Frequency |
|------|---------|-----------|-----------|
| `WELCOME` | User registration | None | Once per user |
| `NEW_PROPERTY` | New property in favorite city | Yes | Every 30min, max 2/user/day |
| `SUGGESTION` | Daily heuristic match | Yes | Daily 10h SP time, every 3 days if ≥1 favorite |

### Push Status Values

| Status | Description |
|--------|-------------|
| `PENDING` | Notification created, push not yet sent |
| `SENT` | Push sent successfully to Expo |
| `FAILED` | Push failed (all tokens failed) |
| `SKIPPED` | Push skipped (user disabled, no active token) |

### Platform Enum

| Value | Description |
|-------|-------------|
| `IOS` | Apple iOS device |
| `ANDROID` | Android device |

---

## 6. Push Notification Payload

### Expo Push Message Format

Sent to `https://exp.host/--/api/v2/push/send`:

```json
[
  {
    "to": "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]",
    "title": "Novo imóvel disponível! 🏠",
    "body": "Novo imóvel em São Paulo!",
    "sound": "default",
    "data": {
      "notificationId": 123,
      "type": "NEW_PROPERTY",
      "propertyId": 456,
      "url": "penelope://imoveis/detalhes-imovel/456"
    }
  }
]
```

### Data Object Fields

| Field | Type | Description |
|-------|------|-------------|
| notificationId | long | Internal notification ID |
| type | string | `WELCOME`, `NEW_PROPERTY`, `SUGGESTION` |
| propertyId | long/null | Advertisement ID (null for WELCOME) |
| url | string/null | Deep link URL (null for WELCOME) |

### App Handling (React Native / Expo)

```typescript
// App.js or notification handler
import * as Notifications from 'expo-notifications';

Notifications.addNotificationResponseReceivedListener(response => {
  const data = response.notification.request.content.data;
  
  if (data.url) {
    // Navigate to deep link
    navigation.navigate('PropertyDetail', { id: data.propertyId });
    // OR use Linking
    Linking.openURL(data.url);
  }
});

// Handle foreground notifications
Notifications.setNotificationHandler({
  handleNotification: async () => ({
    shouldShowAlert: true,
    shouldPlaySound: true,
    shouldSetBadge: true,
  }),
});
```

---

## 7. Deep Links

### Configuration (application.yml)

```yaml
app:
  deeplink:
    scheme: "penelope"
    advertisement-path: "imoveis/detalhes-imovel"
```

### Format

```
{scheme}://{advertisementPath}/{advertisementId}
```

### Examples

| Property ID | Deep Link |
|-------------|-----------|
| 456 | `penelope://imoveis/detalhes-imovel/456` |
| 789 | `penelope://imoveis/detalhes-imovel/789` |

### Mobile App Setup

**iOS (Info.plist)**:
```xml
<key>CFBundleURLTypes</key>
<array>
  <dict>
    <key>CFBundleURLSchemes</key>
    <array>
      <string>penelope</string>
    </array>
  </dict>
</array>
```

**Android (AndroidManifest.xml)**:
```xml
<intent-filter>
  <action android:name="android.intent.action.VIEW" />
  <category android:name="android.intent.category.DEFAULT" />
  <category android:name="android.intent.category.BROWSABLE" />
  <data android:scheme="penelope" />
</intent-filter>
```

**React Native (Linking)**:
```typescript
import { Linking } from 'react-native';

// Handle app launched from deep link
Linking.getInitialURL().then(url => {
  if (url?.startsWith('penelope://')) {
    handleDeepLink(url);
  }
});

// Handle app already running
Linking.addEventListener('url', ({ url }) => {
  handleDeepLink(url);
});

function handleDeepLink(url: string) {
  // penelope://imoveis/detalhes-imovel/456
  const match = url.match(/imoveis\/detalhes-imovel\/(\d+)/);
  if (match) {
    const propertyId = parseInt(match[1], 10);
    navigation.navigate('PropertyDetail', { id: propertyId });
  }
}
```

---

## 8. Scheduling Configuration

All scheduling is configurable via `application.yml`:

```yaml
app:
  notification:
    expo:
      access-token: "${EXPO_ACCESS_TOKEN}"
      batch-size: 100
      connect-timeout-ms: 5000
      read-timeout-ms: 10000
      max-retries: 3
    scheduling:
      shedlock:
        enabled: true
      new-property:
        cron: "0 */30 * * * *"
        zone: "America/Sao_Paulo"
        max-per-user-per-day: 2
      suggestion:
        cron: "0 0 10 * * *"
        zone: "America/Sao_Paulo"
        interval-days: 3
        min-favorites: 1
      receipts:
        cron: "0 */15 * * * *"
        zone: "America/Sao_Paulo"
        lookback-minutes: 15
```

### Job Details

| Job | Cron | Zone | Description |
|-----|------|------|-------------|
| New Property | `0 */30 * * * *` | America/Sao_Paulo | Every 30 minutes, checks properties from last 24h |
| Suggestions | `0 0 10 * * *` | America/Sao_Paulo | Daily at 10:00 AM São Paulo time |
| Receipts | `0 */15 * * * *` | America/Sao_Paulo | Every 15 minutes, checks Expo receipts |

### ShedLock (Distributed Locking)

- Enabled via `app.notification.scheduling.shedlock.enabled: true`
- Uses database table `shedlock` (created by Flyway migration V12)
- Prevents duplicate job execution in clustered deployments
- Lock names: `newPropertyNotificationJob`, `suggestionNotificationJob`, `receiptsJob`

---

## 9. Frontend Integration Checklist

- [ ] **On App Launch**: Register device token via `POST /v1/devices`
- [ ] **On Logout**: Unregister token via `DELETE /v1/devices/{token}`
- [ ] **Settings Screen**: Fetch preferences via `GET /v1/users/me/notifications/preferences`
- [ ] **Settings Screen**: Update preferences via `PUT /v1/users/me/notifications/preferences`
- [ ] **Notifications Tab**: Fetch paginated list via `GET /v1/users/me/notifications`
- [ ] **Badge Count**: Fetch unread count via `GET /v1/users/me/notifications/unread-count`
- [ ] **Tap Notification**: Mark as read via `PATCH /v1/users/me/notifications/{id}/read`
- [ ] **Mark All Read**: `PATCH /v1/users/me/notifications/read-all`
- [ ] **Handle Deep Links**: Parse `penelope://imoveis/detalhes-imovel/{id}` and navigate
- [ ] **Foreground Notifications**: Configure `expo-notifications` handler
- [ ] **Background/Badge**: Implement badge count sync on app foreground

---

## 10. Testing Endpoints (Swagger UI)

Available at: `https://api.penelope.com/swagger-ui.html` (when springdoc enabled)

Or OpenAPI JSON: `https://api.penelope.com/v3/api-docs`

---

## 11. Sequence Diagram: New Property Flow

```mermaid
sequenceDiagram
    participant User
    participant App
    participant API
    participant DB
    participant Expo

    Note over API: Scheduled Job (every 30min)
    API->>DB: Find new properties (last 24h)
    API->>DB: Find users with favorite cities
    API->>DB: Check user preferences & daily limit
    API->>DB: Create Notification (pushStatus=PENDING/SKIPPED)
    alt Has active token & push enabled
        API->>App: @Async sendPushAsync()
        App->>Expo: POST /push/send (batch 100)
        Expo-->>App: ticket IDs
        App->>DB: Update notification (pushStatus=SENT, ticketId)
    end
    Note over API: Receipts Job (every 15min)
    API->>Expo: POST /push/getReceipts (ticket IDs)
    Expo-->>API: receipts (DeviceNotRegistered?)
    alt DeviceNotRegistered
        API->>DB: Mark token inactive
    end
```

---

## 12. Version History

| Version | Date | Changes |
|---------|------|---------|
| 1.0.0 | 2026-01-15 | Initial release - Notifications module |

---

*Generated for Penelope Mobile API - Notifications Module*
*For questions, contact the backend team*