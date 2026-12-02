# PROJECT SETUP PAYMENT GATEWAY

## 1. Setup Environment

- Java 21+
- Maven 3.9+
- Docker Desktop

---

# HOW TO USE

## 1. Docker Compose

Menjalankan:

- PostgreSQL (port: 5442)
- Kafka (port: 9092)
- Payment Gateway (port: 8080)

```bash
docker compose up -d
```

## 2. Cek Status

```bash
docker compose ps
```

Ketiga container harus `Up (healthy)`.

## 3. URL Aplikasi

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- Health: `http://localhost:8080/actuator/health`

## 4. Ambil Access Token

```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","account":"1234567890"}'
```

Gunakan `accessToken` sebagai Bearer token di setiap request.

## 5. API & Postman

- `POST /api/payments` membuat pembayaran
- `GET /api/payments/{paymentId}` detail pembayaran
- Swagger UI: klik **Authorize**, paste access token

Import `postman/PaymentGateway.postman_collection.json` lalu **Run Collection** untuk menguji semua
endpoint.

## 6. Alur Pembayaran

```mermaid
sequenceDiagram
    autonumber
    participant C as Channel
    participant PG as Payment Gateway
    participant DB as PostgreSQL
    participant CB as Core Banking
    participant BL as Biller
    participant K as Kafka

    C->>PG: POST /api/payments
    PG->>DB: cek orderId
    alt orderId sudah ada
        PG-->>C: transaksi lama
    end
    PG->>DB: simpan PENDING
    PG->>CB: POST /api/corebank/debit
    alt saldo kurang
        CB-->>PG: ditolak
        PG->>DB: update FAILED
        PG-->>C: FAILED
    else debit berhasil
        CB-->>PG: corebankReference
        PG->>BL: POST /api/biller/pay
        alt biller gagal
            BL-->>PG: ditolak
            PG->>DB: update FAILED + corebankReference
            PG-->>C: FAILED
        else berhasil
            BL-->>PG: billerReference
            PG->>DB: update SUCCESS
            PG->>K: publish event
            PG-->>C: SUCCESS
        end
    end
```

## 7. Testing

```bash
mvn test
```

## 8. Stop Aplikasi

```bash
docker compose down
```
