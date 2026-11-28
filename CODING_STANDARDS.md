# Team Java & Spring Boot Coding Standards

## 1. API Versioning & Routing
- All REST endpoints MUST be prefixed with `/api/v1/`.
- Unversioned routes like `/refunds` or `/api/refunds` are strictly forbidden.

## 2. Primary Key & Resource Identifiers
- Every entity and request/response DTO MUST use `java.util.UUID` for resource IDs.
- Auto-incrementing `Long` or `Integer` IDs are banned in public APIs.

## 3. Standard HTTP Response Envelope
- Every controller method MUST return responses wrapped inside `ApiEnvelope<T>`.
- Never return raw domain entities or un-enveloped maps directly from a `@RestController`.
