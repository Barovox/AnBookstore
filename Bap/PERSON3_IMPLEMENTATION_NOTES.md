# Person 3 implementation – Cart, Order, Recommendation and shared UI

## Files added

- `backend/src/main/java/com/bookstore/person3/**`: entities, repositories, services, controllers, DTOs and scheduled job.
- `backend/src/main/resources/db/migration/V3__person3_cart_wishlist_view_history.sql`: creates `cart_items`, `wishlist_items`, and `view_history`.
- `backend/src/main/resources/templates/fragments/layout.html`: shared layout, navbar, footer, alerts, confirm modal and pagination fragment.
- `backend/src/main/resources/templates/index.html`, `cart/**`, `wishlist/**`, `checkout/**`, `order/**`, `manager/**`.
- `backend/src/main/resources/static/css/app.css` and `static/js/app.js`.

## Database assumptions taken from the uploaded project

This implementation is based on the latest uploaded `database/sql/bookstore.sql` and the current backend migration files. That project currently uses:

- Login/customer table: `customer` (`customer_id`), not `users`.
- Book table: `book` (`book_id`) and stock table `book_inventory`.
- Orders: `sales_order` (`order_id`) and `order_details`.
- PostgreSQL schema: `bookstore`.

The current `UserService` exposes `getCurrentCustomer()`, so Person 3 uses that method for customer-only routes. Do not rename these tables to `users` without a coordinated database migration and corresponding changes by Person 1.

## Book-module integration

The uploaded project does not yet contain Person 2's `Book` entity or `BookService`. To keep Person 3 code compatible with the project as it currently exists, `BookInventoryService` is a small adapter that reads `book` and updates `book_inventory` using the actual uploaded schema. It exposes the same responsibilities needed by checkout: `getActive`, `decreaseStock`, and `increaseStock`. When Person 2 merges their service, this adapter can be changed to delegate to `BookService` without changing CartService or OrderService.

Person 2 should call `ViewHistoryService.record(userId, bookId)` on a signed-in customer's book-detail view. Person 2's review service can call `OrderService.hasDelivered(userId, bookId)` before allowing a review.

## Important integration notes

1. Flyway applies V3 after the existing V1 and V2 migrations. Do not edit an already-applied V1 migration; add a later migration for future schema changes.
2. The uploaded `SecurityConfig` is still temporary `permitAll()`. Person 1 must apply the agreed role restrictions before deployment: customer routes for `CUSTOMER`, manager routes for `MANAGER`/`ADMIN`.
3. The shared layout expects Person 1's login/profile routes and Person 2's `/books` routes to be present after the modules are merged.
4. Checkout uses a conditional atomic stock update inside the order transaction. If stock is no longer sufficient, the transaction fails and the order/cart changes roll back.
5. `OrderTimeoutJob` cancels PENDING orders older than 24 hours and restores their stock. Scheduling is already enabled by `@EnableScheduling` in `BookstoreApplication`.
6. `OrderDetailRepository.sumByCategory(fromDate, toDate)` returns `CategorySales` for Person 1's report module.

## Run and verify

From `backend/` run:

```bash
mvn clean test
mvn spring-boot:run
```

Use the PostgreSQL configuration from the root `.env.example`. Test with a logged-in CUSTOMER account and existing active books with matching `book_inventory` rows. Maven was not installed in the generation environment, so a successful Maven build has not been claimed; run the commands above in the project environment before merging.
