# Person 3 file index

The Person 3 Java source is under `backend/src/main/java/com/bookstore/person3/`.

- `entity/`: CartItem, WishlistItem, Order, OrderDetail, OrderStatus, ViewHistory.
- `repository/`: persistence and the category-sales query used by Person 1.
- `service/`: cart, wishlist, checkout/order, view history, stock adapter and recommendation logic.
- `controller/`: home, cart, wishlist, checkout, customer orders, manager orders and recommendation API.
- `job/`: automatic cancellation of PENDING orders older than 24 hours.
- `backend/src/main/resources/db/migration/V3__person3_cart_wishlist_view_history.sql`: Person 3 tables.
- `backend/src/main/resources/templates/`: shared layout and Person 3 pages.
- `backend/src/main/resources/static/`: shared CSS and JavaScript.

See `PERSON3_IMPLEMENTATION_NOTES.md` before merging.
