# VoyageCraft — Travel Reservation Platform

VoyageCraft is a modular **Spring Boot microservices** travel reservation platform with **Eureka Service Discovery**, **Spring Cloud API Gateway**, **JWT Authentication & Role-Based Access Control (RBAC)**, **PostgreSQL**, a **React + Vite Frontend**, **Docker Compose**, and **Terraform infrastructure as code for AWS**.

---

## Architecture

| Component | Port | Responsibility | Database |
|---|---|---|---|
| **Eureka Server** | `8761` | Service Registry & Discovery | — |
| **API Gateway** | `8090` | Load-balanced routing (`lb://`), CORS, error handling | — |
| **Auth Service** | `8081` | Registration, BCrypt, JWT generation & validation, RBAC, Admin user management | `voyagecraft_auth` |
| **Package Service** | `8082` | Travel packages CRUD, dynamic search/filters, reviews & ratings, seat reserve/release | `voyagecraft_package` |
| **Booking Service** | `8083` | Reservations, smart group/promo discounts, Saga cancellation + refund | `voyagecraft_booking` |
| **Payment Service** | `8084` (internal) | Simulated payment transactions (`TXN-*`), capacity reservation, refund compensation | `voyagecraft_payment` |
| **Frontend (React)** | `3000` / `5173` | Interactive Travel Explorer, Booking + Promo Preview, My Bookings, Admin Console | — |

```mermaid
sequenceDiagram
    participant UI as React UI / Nginx
    participant GW as API Gateway
    participant AUTH as Auth Service
    participant PKG as Package Service
    participant BOOK as Booking Service
    participant PAY as Payment Service
    UI->>GW: Register / login / browse through /api
    GW->>AUTH: Route auth requests via Eureka
    GW->>PKG: Route catalog and recommendation requests via Eureka
    UI->>GW: POST /bookings with JWT
    GW->>BOOK: Route booking request via Eureka
    BOOK->>PKG: Load current package price via Eureka
    BOOK->>PAY: Create payment with internal service token
    PAY->>PKG: Reserve seats with internal service token
    PAY-->>BOOK: Payment result and transaction ID
    BOOK-->>UI: Confirmed booking with catalog-derived total
    UI->>GW: Cancel own booking with JWT
    GW->>BOOK: Validate booking ownership
    BOOK->>PAY: Refund payment with internal service token
    PAY->>PKG: Release seats with internal service token
    BOOK-->>UI: Cancelled booking after compensation succeeds
```

---

## Key Features & Innovations

- **JWT Security & RBAC**: All 4 core services validate HS256 JWTs (`JwtUtil` + `JwtAuthenticationFilter`) with explicit expiration & error handling (`401`/`403` JSON). Admin endpoints (`POST/PUT/DELETE /packages`, `GET /auth/admin/users`, `GET /bookings`, `GET /payments`) require `ROLE_ADMIN`.
  - Admin seeding is disabled by default. For a local demo only, set `SEED_ADMIN=true` and choose a unique `DEMO_ADMIN_PASSWORD` of at least 12 characters in `.env`; the frontend does not contain admin credentials.
- **Dynamic Package Search & Reviews**: Filter packages by destination/keyword, category (`BEACH`, `ADVENTURE`, `HERITAGE`, `LUXURY`), max price, and available seats (`GET /packages/search`), plus authenticated ratings & reviews (`POST /packages/{id}/reviews`) with automatic `averageRating` updates.
- **Smart Group & Promo Discount Engine**: Automatic 10% group discount for 4+ travelers plus promo codes (`VOYAGE10` for +10%, `SUMMER20` for +20%).
- **Personalized Trip Recommendations**: Explainable catalog matches ranked by destination/category, budget, party size, ratings, and available seats.
- **Distributed Saga Refund Compensation**: Cancelling a `CONFIRMED` booking (`PUT /bookings/{id}/cancel`) triggers `booking-service` → `payment-service` (`REFUNDED`) → `package-service` (restores available seats atomically).
- **Trusted Pricing and Service Mutations**: Booking totals are recalculated from catalog prices; payment and inventory mutations require the shared internal service token, and repeat payment requests for a booking return the existing payment.

---

## Quick Start with Docker Compose (Recommended)

Create a local `.env` from `.env.example` and replace the secret placeholders before starting the stack:

```bash
cp .env.example .env
docker compose up -d --build
```

The `SERVICE_TOKEN` is used for internal booking/payment/inventory mutations. Keep `.env` out of version control.

- **Frontend UI**: http://localhost:3000
- **API Gateway**: http://localhost:8090
- **Eureka Dashboard**: http://localhost:8761

To demonstrate discovery and gateway load balancing, scale stateless services after the stack is up, for example: `docker compose up -d --scale package-service=2 --scale booking-service=2 --scale payment-service=2`. Services communicate over the private Compose network; only the frontend, gateway, and local Eureka dashboard publish host ports.

---

## Local Development (Without Docker)

1. Ensure PostgreSQL is running on `localhost:5432` (username `postgres`, password `1234`) with databases `voyagecraft_auth`, `voyagecraft_package`, `voyagecraft_booking`, `voyagecraft_payment`.
2. Start services in order:
   `eureka-server` → `auth-service` → `package-service` → `booking-service` → `payment-service` → `api-gateway`
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
3. Start the React frontend:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Open http://localhost:5173

---

## Running Tests (JUnit 5 + AssertJ + Spring Boot Test)

Services include unit and integration (`@SpringBootTest` + `MockMvc` + H2) tests. Booking integration tests verify the payment-service request contract:

```powershell
foreach ($s in @("eureka-server","auth-service","package-service","booking-service","payment-service","api-gateway")) {
  pushd $s; .\mvnw.cmd test; popd
}
```

---

## Cloud Deployment with Terraform (AWS)

See [`infra/terraform/`](infra/terraform/main.tf) for VPC, Subnet, Security Group, and EC2 provisioning that automatically installs Docker and launches the full VoyageCraft stack. Set non-default `db_password`, `jwt_secret`, and `service_token` values using a private `terraform.tfvars` file or environment variables. Only the frontend port is public by default; Eureka and the API gateway remain inside the host/network. Configure `ssh_cidr` to your current IP range only if SSH access is needed.

```bash
cd infra/terraform
terraform init
terraform validate
terraform plan
terraform apply
```

## Personalized Trip Recommendations

The package service exposes `GET /packages/recommendations` with optional `category`, `query`, `maxPrice`, and `travelers` parameters. It filters inactive or undersized trips, ranks matches using destination/category preferences and ratings, and returns an explainable match score. The React frontend's **Find my trip** action uses the same endpoint.

Outputs include `frontend_url`, `api_gateway_url`, `eureka_dashboard_access`, and `instance_public_ip`.
