# An Bookstore

Online bookstore – Web Application Development course project.

## 1. Overview
Customers browse, order and review books; managers update stock; admins manage users and view reports.

Person 2's catalog pages are available at `/books`; managers can maintain books, categories,
authors and publishers under `/manager/books`, `/manager/categories`, `/manager/authors`
and `/manager/publishers`. Customers can review delivered books and manage their reviews at
`/my/reviews`.

## 2. Team members and roles
| Member | Responsibilities |
|---|---|
| Person 1 | Project skeleton, Auth, User, Admin, Reports |
| Person 2 | Catalog, Review, Database |
| Person 3 | Cart, Order, Recommendations, Shared UI |

## 3. Tech stack
Java 17 · Spring Boot 3.5.7 · Spring Security · Thymeleaf · Bootstrap 5 · PostgreSQL 16 · Flyway · Apache POI · Chart.js 4

## 4. Requirements
- JDK 17+
- Maven 3.9+ (or the Maven bundled with IntelliJ)
- PostgreSQL 14+ or Docker

## 5. Setup
```bash
cp .env.example .env        # then set DB_PASSWORD and the test passwords
docker compose up -d db     # start PostgreSQL with Docker
```

## 6. Environment variables
See `.env.example`. Required: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.

## 7. Run locally
```bash
cd backend
mvn spring-boot:run
```
Open http://localhost:8080

Optional: load 50 real books (NXB Kim Đồng catalog; safe to run more than once). Run it from the
repository root after the app has started once, so Flyway has created the tables:
```bash
psql -h localhost -U bookstore -d bookstore -f database/sql/sample_books.sql
```
Replace `bookstore` after `-U` with your `DB_USERNAME` if it is different.

## 8. Run tests
```bash
cd backend
mvn test
```

## 9. Known limitations
- Catalog cover images are stored on local disk (`uploads/covers` by default). Docker Compose
  uses a named volume; Render needs a persistent disk or an object-storage service for durable
  uploads across redeployments.
- Catalog/review schema additions are in Flyway migration V4. Sample books are in
  `database/sql/sample_books.sql`; demo customers, orders and reviews have not yet been added.

## 10. Demo link
(to be updated after deploying to Render)

## 11. Test accounts
| Role | Email | Password |
|---|---|---|
| Admin | admin@test.com | Admin123! |
| Manager | manager@test.com | Manager123! |
| Customer | customer@test.com | Customer123! |

## 12. Screenshots
(to be updated at the end of the project)
