from django.db import models


class ExistingTable(models.Model):
    class Meta:
        abstract = True
        managed = False


class Publisher(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="publisher_id")
    name = models.CharField(max_length=150, unique=True, db_column="publisher_name")
    email = models.CharField(max_length=254, null=True, blank=True)
    phone = models.CharField(max_length=30, null=True, blank=True)
    website = models.CharField(max_length=255, null=True, blank=True)
    address_line = models.CharField(max_length=255, null=True, blank=True)
    city = models.CharField(max_length=100, null=True, blank=True)
    country = models.CharField(max_length=100, null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta(ExistingTable.Meta):
        db_table = "publisher"

    def __str__(self):
        return self.name


class Category(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="category_id")
    name = models.CharField(max_length=100, unique=True, db_column="category_name")
    description = models.TextField(null=True, blank=True)
    parent = models.ForeignKey("self", null=True, blank=True, on_delete=models.SET_NULL, db_column="parent_category_id")
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta(ExistingTable.Meta):
        db_table = "category"
        ordering = ["name"]

    def __str__(self):
        return self.name


class Author(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="author_id")
    first_name = models.CharField(max_length=100)
    last_name = models.CharField(max_length=100)
    biography = models.TextField(null=True, blank=True)
    date_of_birth = models.DateField(null=True, blank=True)
    country = models.CharField(max_length=100, null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta(ExistingTable.Meta):
        db_table = "author"
        ordering = ["last_name", "first_name"]

    @property
    def full_name(self):
        return f"{self.last_name} {self.first_name}"

    def __str__(self):
        return self.full_name


class Book(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="book_id")
    isbn = models.CharField(max_length=17, unique=True, null=True, blank=True)
    title = models.CharField(max_length=255)
    subtitle = models.CharField(max_length=255, null=True, blank=True)
    description = models.TextField(null=True, blank=True)
    publisher = models.ForeignKey(Publisher, on_delete=models.PROTECT, db_column="publisher_id")
    category = models.ForeignKey(Category, on_delete=models.PROTECT, db_column="category_id")
    publication_date = models.DateField(null=True, blank=True)
    edition = models.CharField(max_length=50, null=True, blank=True)
    language = models.CharField(max_length=50, default="Vietnamese")
    page_count = models.IntegerField(null=True, blank=True)
    format = models.CharField(max_length=30, null=True, blank=True)
    list_price = models.DecimalField(max_digits=12, decimal_places=2)
    weight_grams = models.IntegerField(null=True, blank=True)
    cover_image_url = models.TextField(null=True, blank=True)
    is_active = models.BooleanField(default=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)
    version = models.IntegerField(default=0)

    class Meta(ExistingTable.Meta):
        db_table = "book"
        ordering = ["title"]


class BookAuthor(ExistingTable):
    # The table's key is (book_id, author_id) and it has no id column. Django 4.2 has no
    # composite keys, so book is declared as the key only to stop Django selecting "id".
    # A row is not identified by pk: filter by both columns and never call save() to update.
    book = models.ForeignKey(Book, primary_key=True, on_delete=models.CASCADE, db_column="book_id")
    author = models.ForeignKey(Author, on_delete=models.RESTRICT, db_column="author_id")
    author_order = models.SmallIntegerField(default=1)
    contribution = models.CharField(max_length=50, default="Author")

    class Meta(ExistingTable.Meta):
        db_table = "book_author"
        unique_together = (("book", "author"),)


class BookInventory(ExistingTable):
    book = models.OneToOneField(Book, primary_key=True, on_delete=models.CASCADE, db_column="book_id")
    quantity_on_hand = models.IntegerField(default=0)
    quantity_reserved = models.IntegerField(default=0)
    reorder_level = models.IntegerField(default=5)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta(ExistingTable.Meta):
        db_table = "book_inventory"

    @property
    def available_quantity(self):
        return max(0, self.quantity_on_hand - self.quantity_reserved)


class Customer(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="customer_id")
    first_name = models.CharField(max_length=100)
    last_name = models.CharField(max_length=100)
    email = models.CharField(max_length=254, unique=True)
    phone = models.CharField(max_length=30, unique=True, null=True, blank=True)
    password_hash = models.TextField()
    date_of_birth = models.DateField(null=True, blank=True)
    is_active = models.BooleanField(default=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta(ExistingTable.Meta):
        db_table = "customer"

    @property
    def full_name(self):
        return f"{self.last_name} {self.first_name}"


class Employee(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="employee_id")
    first_name = models.CharField(max_length=100)
    last_name = models.CharField(max_length=100)
    email = models.CharField(max_length=254, unique=True)
    phone = models.CharField(max_length=30, unique=True, null=True, blank=True)
    password_hash = models.TextField()
    role = models.CharField(max_length=20, default="MANAGER")
    is_active = models.BooleanField(default=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta(ExistingTable.Meta):
        db_table = "employee"

    @property
    def full_name(self):
        return f"{self.last_name} {self.first_name}"


class AccountView(ExistingTable):
    """Read-only database view over customer and employee."""

    key = models.CharField(max_length=30, primary_key=True, db_column="account_key")
    account_type = models.CharField(max_length=20)
    account_id = models.BigIntegerField()
    full_name = models.CharField(max_length=201)
    email = models.CharField(max_length=254)
    phone = models.CharField(max_length=30, null=True)
    role = models.CharField(max_length=20)
    is_active = models.BooleanField()
    created_at = models.DateTimeField()
    locked_until = models.DateTimeField(null=True)

    class Meta(ExistingTable.Meta):
        db_table = "account_view"


class LoginLock(ExistingTable):
    email = models.CharField(max_length=254, primary_key=True)
    failed_count = models.IntegerField(default=0)
    locked_until = models.DateTimeField(null=True, blank=True)

    class Meta(ExistingTable.Meta):
        db_table = "login_lock"


class AuditLog(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="audit_log_id")
    employee = models.ForeignKey(Employee, null=True, blank=True, on_delete=models.SET_NULL, db_column="employee_id")
    customer = models.ForeignKey(Customer, null=True, blank=True, on_delete=models.SET_NULL, db_column="customer_id")
    action = models.CharField(max_length=20)
    entity_name = models.CharField(max_length=50)
    entity_id = models.BigIntegerField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta(ExistingTable.Meta):
        db_table = "audit_log"
        ordering = ["-created_at"]


class CartItem(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="cart_item_id")
    customer = models.ForeignKey(Customer, on_delete=models.CASCADE, db_column="customer_id")
    book = models.ForeignKey(Book, on_delete=models.CASCADE, db_column="book_id")
    quantity = models.IntegerField(default=1)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta(ExistingTable.Meta):
        db_table = "cart_items"
        unique_together = (("customer", "book"),)


class WishlistItem(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="wishlist_item_id")
    customer = models.ForeignKey(Customer, on_delete=models.CASCADE, db_column="customer_id")
    book = models.ForeignKey(Book, on_delete=models.CASCADE, db_column="book_id")
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta(ExistingTable.Meta):
        db_table = "wishlist_items"
        unique_together = (("customer", "book"),)


class ViewHistory(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="view_history_id")
    customer = models.ForeignKey(Customer, on_delete=models.CASCADE, db_column="customer_id")
    book = models.ForeignKey(Book, on_delete=models.CASCADE, db_column="book_id")
    viewed_at = models.DateTimeField(auto_now_add=True)

    class Meta(ExistingTable.Meta):
        db_table = "view_history"


class SalesOrder(ExistingTable):
    STATUS_CHOICES = (
        ("Pending", "Pending"), ("Confirmed", "Confirmed"), ("Processing", "Processing"),
        ("Shipped", "Shipped"), ("Delivered", "Delivered"), ("Cancelled", "Cancelled"),
        ("Returned", "Returned"),
    )
    id = models.BigAutoField(primary_key=True, db_column="order_id")
    customer = models.ForeignKey(Customer, on_delete=models.PROTECT, db_column="customer_id")
    order_date = models.DateTimeField(auto_now_add=True)
    order_status = models.CharField(max_length=20, choices=STATUS_CHOICES, default="Pending")
    recipient_name = models.CharField(max_length=150)
    recipient_phone = models.CharField(max_length=30)
    shipping_address = models.CharField(max_length=255)
    shipping_city = models.CharField(max_length=100)
    shipping_postal = models.CharField(max_length=20, null=True, blank=True)
    shipping_country = models.CharField(max_length=100, default="Vietnam")
    shipping_fee = models.DecimalField(max_digits=12, decimal_places=2, default=0)
    discount_amount = models.DecimalField(max_digits=12, decimal_places=2, default=0)
    customer_note = models.TextField(null=True, blank=True)
    completed_at = models.DateTimeField(null=True, blank=True)

    class Meta(ExistingTable.Meta):
        db_table = "sales_order"
        ordering = ["-order_date"]

    @property
    def status(self):
        return self.order_status


class OrderDetail(ExistingTable):
    # Composite key (order_id, book_id): see BookAuthor.
    order = models.ForeignKey(SalesOrder, primary_key=True, on_delete=models.CASCADE, db_column="order_id")
    book = models.ForeignKey(Book, on_delete=models.PROTECT, db_column="book_id")
    quantity = models.IntegerField()
    unit_price = models.DecimalField(max_digits=12, decimal_places=2)
    discount_percent = models.DecimalField(max_digits=5, decimal_places=2, default=0)

    class Meta(ExistingTable.Meta):
        db_table = "order_details"
        unique_together = (("order", "book"),)


class Review(ExistingTable):
    id = models.BigAutoField(primary_key=True, db_column="review_id")
    book = models.ForeignKey(Book, on_delete=models.CASCADE, db_column="book_id")
    customer = models.ForeignKey(Customer, on_delete=models.CASCADE, db_column="customer_id")
    rating = models.SmallIntegerField()
    comment = models.TextField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    class Meta(ExistingTable.Meta):
        db_table = "review"
        unique_together = (("customer", "book"),)
        ordering = ["-created_at"]
