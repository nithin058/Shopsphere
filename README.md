# ShopSphere — Multi-Vendor E-Commerce Platform

A full-stack multi-vendor e-commerce application with three role-specific experiences (**Customer Storefront**, **Vendor Portal**, and **Admin Dashboard**) built with **Java 21 / Spring Boot 4.1.2**, **Angular 22**, **MySQL 8**, and **Cloudinary**.

---

## Repository Structure

```text
Shopsphere/
├── Shopsphere-backend/        # Spring Boot 4.1.2 REST API (Maven Wrapper, Flyway, Spring Security 7)
├── Shopsphere-frontend/       # Angular 22 SPA (zoneless, signals, lazy routes, SCSS)
└── docker-compose.phase11.yml # Optional local services (Redis, MongoDB, Kafka, Mailpit)
```

---

## Key Features

### Experiences
- **Customer Storefront:** Responsive homepage, live category/price/search/sort filtering, product details with optimized Cloudinary galleries, AI shopping assistant widget (Gemini REST API with live-catalog fallback), cart, idempotent checkout, and order history/cancellation.
- **Vendor Portal:** Scoped dashboard, product & inventory management, validated Cloudinary image uploads, vendor order fulfillment, sales metrics, and store profile management.
- **Admin Dashboard:** Platform KPIs and SVG charts, order management, customer directory, category & vendor lifecycle management, inventory overview, and Transactional Outbox observability.

### Engineering & Architecture
- **Database & Migrations:** MySQL 8 with Flyway (`V1`–`V17`), pessimistic locking on inventory/checkout/OTP/refresh rotation, performance indexes (`V12`), and idempotent `dev` seeding (`DevDataSeeder`).
- **Transactional Outbox Pattern (`V13`):** Reliable at-least-once event publishing (`FOR UPDATE SKIP LOCKED`), per-consumer idempotency (`processed_events`), exponential retry backoff, and dead-letter replay endpoints.
- **Observability & Docs:** Springdoc OpenAPI / Swagger UI (`3.3.1`, Bearer JWT Authorize), rolling Logback logs (`.log.gz`), Spring profiles (`dev`, `test`, `prod`), and Spring Boot Actuator + Micrometer Prometheus.
- **Security (Phases 1–9):**
  - BCrypt (cost 12) password hashing, timing-safe login fallback, opt-in Admin bootstrap runner (`V14`)
  - Spring Security 7 stateless `SecurityFilterChain`, CORS, security headers, RFC 7807 `401`/`403` JSON responses
  - HS256 JWT access tokens (`15m`) + SHA-256-hashed rotating refresh tokens with token-family replay detection (`V15`)
  - RBAC (`CUSTOMER`, `VENDOR`, `ADMIN`) via URL rules + `@PreAuthorize` defense in depth
  - Customer self-service `/api/v1/me/**` & strict cross-customer isolation
  - Service-layer vendor ownership enforcement across products, inventory, images, profiles, and orders
  - OTP-based password recovery (salted SHA-256, `SecureRandom`, attempt lockout, cooldown, rate limit, concurrency lock, SMTP) (`V16`)
  - Conditional Google OAuth2 login (verified email, safe account linking, fragment JWT redirect) (`V17`)
  - Hardened Cloudinary uploads (extension + MIME + magic-byte signature + `ImageIO` decode/bounds, max 8 images/product, UUID `public_id`, orphan cleanup, DTO-only responses)

---

## Tech Stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 4.1.2, Spring Security 7, Spring Data JPA, Hibernate 7, Flyway, MySQL 8, JJWT 0.13.0 (`jjwt-gson`), Cloudinary SDK 2.7.0, Springdoc OpenAPI 3.3.1, Micrometer Prometheus, H2 (test) |
| Frontend | Angular 22 (`^22.1.0`), TypeScript (`~6.0.2`), RxJS (`~7.8.0`), SCSS, Vitest |

---

## Environment Variables

Do **not** commit credentials. Set these in your shell or deployment environment:

| Variable | Required | Purpose |
| --- | --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `prod` (`dev` defaults to local `shopsphere_db`) | MySQL connection |
| `JWT_SECRET` | `prod` (min 256-bit Base64; `dev` uses ephemeral key if unset) | HS256 JWT signing key |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | For live image uploads | Cloudinary SDK credentials |
| `CORS_ALLOWED_ORIGINS` | Optional (default `http://localhost:4200`) | Allowed frontend origins |
| `GEMINI_API_KEY` | Optional | Enables live Gemini AI shopping assistant |
| `SMTP_ENABLED` + `spring.mail.*` | Optional (default `false`, safe `LOG_ONLY`) | Enables real SMTP delivery for outbox/OTP emails |
| `GOOGLE_OAUTH2_ENABLED` + Google client env vars | Optional (default `false`) | Enables Google OAuth2 login |
| `ADMIN_BOOTSTRAP_ENABLED`, `ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_PASSWORD`, `ADMIN_BOOTSTRAP_NAME` | Optional | One-time idempotent Admin account provisioning |

---

## Getting Started (Windows PowerShell)

### 1. Backend (`http://localhost:8080`)

Ensure MySQL 8 is running with an empty `shopsphere_db` database and `JAVA_HOME` points to JDK 21:

```powershell
cd Shopsphere-backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Run all backend tests (uses isolated in-memory H2, never touches MySQL):

```powershell
cd Shopsphere-backend
.\mvnw.cmd clean package
```

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health Check: `http://localhost:8080/actuator/health`

### 2. Frontend (`http://localhost:4200`)

```powershell
cd Shopsphere-frontend
npm install
npm start
```

Production build:

```powershell
cd Shopsphere-frontend
npm run build
```

---

## Security Notes

- Refresh tokens are stored in `localStorage` in this localhost SPA setup; high-security production deployments should consider `HttpOnly; Secure; SameSite` cookies.
- When enabling live Google OAuth2 in production with stateless APIs, configure a cookie-based `AuthorizationRequestRepository` or scoped session strictly for the `/oauth2/**` handshake.
