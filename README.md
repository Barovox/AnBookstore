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
Python 3.12 · Django 4.2 · Django REST framework · PaddleOCR, VietOCR, EasyOCR · Django sessions · Bootstrap 5 · PostgreSQL 16 · OpenPyXL · Chart.js 4

## 4. Requirements
- Python 3.9 to 3.12 (the OCR libraries do not support newer versions)
- Docker Desktop, for the local PostgreSQL database
- About 4 GB of free disk space and 2 GB of free RAM

## 5. Setup
macOS and Linux, one command:
```bash
./run_local.sh
```
It creates `.env`, installs the libraries, starts the database, loads the 50 sample books and the
test accounts, downloads the OCR models and opens the site on http://localhost:8000/books.
The first run takes several minutes. Run the same command to start the app again later.

The same steps by hand (on Windows use `copy` instead of `cp`, and `python` instead of `python3`):
```bash
cp .env.example .env
docker compose up -d --wait db
cd backend
python3 -m pip install -r requirements.txt
python3 manage.py init_bookstore_schema   # creates the tables only if they do not exist
python3 manage.py migrate
python3 manage.py load_sample_books       # only if the catalog is empty
python3 manage.py create_test_accounts
python3 manage.py prepare_ocr_models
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

   The schema comes from the SQL files in `backend/store/sql`. The Django models use those tables directly.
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

The first OCR request loads the models (about 10 seconds; the first time ever it also
downloads about 150 MB). To do that in advance, run `python3 manage.py prepare_ocr_models`.

For anything other than development use gunicorn with **one** worker, because every worker
loads its own copy of the OCR models (about 1 GB of RAM):
```bash
python3 manage.py collectstatic --noinput
OCR_PRELOAD=true gunicorn bookstore_project.wsgi:application --workers 1 --worker-class gthread --threads 8 --timeout 180
```

### REST API

Base path `/api/v1`. Errors are always `{"code": "...", "message": "..."}`.

| Method and path | Purpose |
|---|---|
| `GET /health` | Liveness, and OCR state (`not_loaded`, `loading`, `ready`, `failed`) |
| `GET /books` | Search. `q`, `categoryId`, `authorId`, `publisherId`, `minPrice`, `maxPrice`, `inStock`, `sort`, `page` (from 0), `size` (10/20/50/100) |
| `GET /books/{id}`, `GET /books/{id}/reviews` | Book details and reviews |
| `POST /books/image-search` | Find books from a cover photo (multipart field `image`) |
| `POST /ocr` | Full OCR output for an image, including each model's reading |
| `GET /categories`, `/authors`, `/publishers` | Filter values |
| `GET /recommendations` | Suggested books |
| `GET /reports/categories` | Sales by category; admin session required |

```bash
curl 'http://localhost:8000/api/v1/books?q=gia&inStock=true'
curl -F 'image=@book-cover.jpg' http://localhost:8000/api/v1/books/image-search
```

Images may be JPEG, PNG or WebP, up to 20 MiB and 50 megapixels. OCR handles one image at a
time; when too many are waiting the API answers 503 with `Retry-After`. A match score is text
similarity from 0 to 100, not a probability. `confident` is false when the best score is below 60:
the book may not be in the catalog.

### OCR architecture

`backend/ocr` is the FA-YOLOCR pipeline running inside Django: PaddleOCR text detection (or a
fine-tuned YOLO11n with `OCR_DETECTOR=yolo` and `OCR_YOLO_WEIGHTS`), perspective-corrected
crops, VietOCR + PaddleOCR + EasyOCR on every crop, then fuzzy fusion of rank-calibrated
confidence, agreement and crop quality. `store/catalog.py` matches the result to the catalog.

Optional: load 50 real books (NXB Kim Đồng catalog; safe to run more than once). Run it from the
repository root after `init_bookstore_schema`:
```bash
psql -h localhost -p 5439 -U bookstore -d bookstore -f database/sql/sample_books.sql
```
Replace `bookstore` after `-U` with your `DB_USERNAME` if it is different.

The sample books get cover images from `backend/static/images/covers/`.
If your database already had the sample books before the covers were added (for example the
Supabase database), run `database/sql/sample_book_covers.sql` once, with `psql` or in the
Supabase SQL Editor. It only fills books that have no cover yet.

### Scheduled jobs

Django has no built-in scheduler, so cron runs these commands. They read `.env` themselves:
```cron
*/15 * * * * cd /path/to/AnBookstore/backend && python3 manage.py cancel_expired_orders >> /tmp/anbookstore-jobs.log 2>&1
0 8 * * *    cd /path/to/AnBookstore/backend && python3 manage.py check_low_stock >> /tmp/anbookstore-jobs.log 2>&1
```
`cancel_expired_orders` cancels orders that have been Pending for more than 24 hours and returns
their books to stock. Before the first run, see what it would do with `--dry-run`. With Docker use
`docker compose exec -T app python manage.py <command>`.

## 8. Run tests
```bash
cd backend
python3 manage.py test
```
Tests create a temporary `test_...` database and need `DB_URL` to point to a **local** PostgreSQL.
Without `DB_URL`, the tests that need PostgreSQL are skipped.

## 9. Known limitations
- Catalog cover images are stored on local disk (`uploads/covers` by default). Docker Compose
  uses a named volume; Render needs a persistent disk or an object-storage service for durable
  uploads across redeployments.
- Catalog/review schema additions are in `backend/store/sql/V4__catalog_review.sql`. Sample books are in
  `database/sql/sample_books.sql`; demo customers, orders and reviews have not yet been added.

## 10. Demo link
(to be updated after deploying to Render)

## 11. Test accounts
Set the three `TEST_..._PASSWORD` variables in `.env`, then run `python3 manage.py create_test_accounts`.
Use the passwords below only on a local machine, because this file is public.

| Role | Email | Password |
|---|---|---|
| Admin | admin@test.com | Admin123! |
| Manager | manager@test.com | Manager123! |
| Customer | customer@test.com | Customer123! |

## 12. Screenshots
(to be updated at the end of the project)
