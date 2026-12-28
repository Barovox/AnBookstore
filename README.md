# An Bookstore

Online bookstore – Web Application Development course project.

## 1. Overview
Customers browse, order and review books; managers update stock; admins manage users and view reports.

Person 2's catalog pages are available at `/books`; managers can maintain books, categories,
authors and publishers under `/manager/books`, `/manager/categories`, `/manager/authors`
and `/manager/publishers`. Customers can review delivered books and manage their reviews at
`/my/reviews`.

When an administrator locks an account, its existing authenticated session is invalidated on
the account's next application request. Existing sessions are also invalidated after a role
change so they cannot keep using stale permissions.

## 2. Team members and roles
| Member | Responsibilities |
|---|---|
| Person 1 | Project skeleton, Auth, User, Admin, Reports |
| Person 2 | Catalog, Review, Database |
| Person 3 | Cart, Order, Recommendations, Shared UI |

## 3. Tech stack
Python 3.11 · Django 4.2 · Django sessions · Bootstrap 5 · PostgreSQL 16 · OpenPyXL · Chart.js 4

## 4. Requirements
- Python 3.11+
- PostgreSQL 14+ or Docker

## 5. Setup
```bash
cp .env.example .env
docker compose up -d db
cd backend
python3 -m pip install -r requirements.txt
python3 manage.py runserver
```

## 6. Environment variables
See `.env.example`. Required: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.

## 6.1 Use Supabase PostgreSQL
The Django app reads the existing `bookstore` PostgreSQL schema. Configure the pooler connection
through `.env`; `DB_URL` may use the original JDBC form or a standard PostgreSQL URL.

1. Create a Supabase project and set its database password.
2. In the Supabase Dashboard, open **Connect** and choose the **Session pooler** connection
   details. Use the pooler for hosted environments that may not support IPv6.
3. Copy `.env.example` to `.env` and put the pooler host, port, database, username and
   database password into `.env` (not `.env.example`). Use a JDBC URL:

   ```dotenv
   DJANGO_DEBUG=true
   DB_URL=jdbc:postgresql://<pooler-host>:<port>/postgres?sslmode=require
   DB_USERNAME=postgres.<project-ref>
   DB_PASSWORD=<your-supabase-database-password>
   ```

   Replace the placeholders with the values shown by Supabase. Keep the JDBC URL, username
   and password as separate variables; do not commit `.env` or paste database credentials
   into source code.
4. Start the app from `backend/`:

   ```bash
   python3 manage.py runserver
   ```

   The existing schema is managed by the SQL migrations in `database/sql` and
   `backend/src/main/resources/db/migration`. The Django models use those tables directly.
5. In Supabase **SQL Editor**, confirm the tables were created:

   ```sql
   SELECT tablename
   FROM pg_tables
   WHERE schemaname = 'bookstore'
   ORDER BY tablename;
   ```

For production, set `DJANGO_DEBUG=false`, `DJANGO_SECRET_KEY`, `ALLOWED_HOSTS`, and the
three database variables in the hosting provider's secret/environment settings.

## 7. Run locally
```bash
cd backend
python3 manage.py runserver
```
Open http://localhost:8000

### Search the catalog by cover image

Run the FA-YOLOCR Flask service from its project folder on port 5000. When Django runs
directly on the same host, its default `OCR_API_URL` is `http://127.0.0.1:5000`. On
`/books`, upload a JPEG, PNG, or WebP cover (up to 9 MiB). Django sends it to
`POST /api/v1/ocr`, reads `title_estimate`, and returns the closest active catalog titles.
The returned match score is text similarity, not a probability that OCR is correct.

The Django endpoint is `POST /api/v1/books/image-search` with a multipart `image` field.
For example:

```bash
curl -s -c /tmp/anbookstore-cookies.txt http://localhost:8000/books >/dev/null
CSRF_TOKEN=$(awk '$6 == "csrftoken" { print $7 }' /tmp/anbookstore-cookies.txt)
curl -b /tmp/anbookstore-cookies.txt \
  -H "X-CSRFToken: $CSRF_TOKEN" \
  -F 'image=@book-cover.jpg' \
  http://localhost:8000/api/v1/books/image-search
```

The OCR service must be reachable from the Django process. If Django runs in Docker,
set `OCR_API_URL` in `.env` to the OCR container's reachable hostname and port rather
than `127.0.0.1`.

Optional: load 50 real books (NXB Kim Đồng catalog; safe to run more than once). Run it from the
repository root after the app has started once, so Flyway has created the tables:
```bash
psql -h localhost -U bookstore -d bookstore -f database/sql/sample_books.sql
```
Replace `bookstore` after `-U` with your `DB_USERNAME` if it is different.

The sample books get cover images from `backend/src/main/resources/static/images/covers/`.
If your database already had the sample books before the covers were added (for example the
Supabase database), run `database/sql/sample_book_covers.sql` once, with `psql` or in the
Supabase SQL Editor. It only fills books that have no cover yet.

## 8. Run tests
```bash
cd backend
python3 manage.py test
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
