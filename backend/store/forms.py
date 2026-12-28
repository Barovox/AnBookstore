"""Forms of the account, manager and admin pages. Field names are the HTML and URL names."""
from django import forms
from django.core.validators import RegexValidator
from django.utils import timezone

from .audit import ACTIONS
from .auth import check_password
from .models import Author, Book, BookInventory, Category, Customer, Employee, Publisher, SalesOrder

ROLE_LABELS = {"CUSTOMER": "Customer", "MANAGER": "Manager", "ADMIN": "Administrator"}
EMPLOYEE_ROLES = [(role, ROLE_LABELS[role]) for role in ("ADMIN", "MANAGER")]
PAGE_SIZES = (10, 20, 50, 100)
PASSWORD_HELP = "8–64 characters with uppercase, lowercase, a digit and a special character."


class BootstrapForm(forms.Form):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        for field in self.fields.values():
            select = isinstance(field.widget, forms.Select)
            field.widget.attrs["class"] = "form-select" if select else "form-control"

    def add_error(self, field, error):
        super().add_error(field, error)
        if field in self.fields:
            attrs = self.fields[field].widget.attrs
            attrs["class"] = attrs["class"].replace(" is-invalid", "") + " is-invalid"

    def first_error(self):
        name, errors = next(iter(self.errors.items()))
        return errors[0] if name == "__all__" else f"{self[name].label}: {errors[0]}"


def text(label, max_length, required=False, **kwargs):
    # empty_value=None stores NULL, not "", in optional columns.
    return forms.CharField(label=label, max_length=max_length, required=required,
                           empty_value="" if required else None, **kwargs)


def long_text(label, rows):
    return forms.CharField(label=label, required=False, empty_value=None,
                           widget=forms.Textarea(attrs={"rows": rows}))


def date(label):
    return forms.DateField(label=label, required=False,
                           widget=forms.DateInput(attrs={"type": "date"}, format="%Y-%m-%d"))


def phone():
    message = "Phone number must start with 0 and have 10–11 digits"
    return forms.CharField(
        label="Phone number", required=False, empty_value=None,
        validators=[RegexValidator(r"^0[0-9]{9,10}\Z", message)],
        widget=forms.TextInput(attrs={"type": "tel", "pattern": "0[0-9]{9,10}", "title": message}))


def new_password(label):
    return forms.CharField(
        label=label, strip=False, help_text=PASSWORD_HELP,
        validators=[RegexValidator(
            r"^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,64}\Z",
            "Password must be 8–64 characters with uppercase, lowercase, a digit and a special character")],
        widget=forms.PasswordInput(attrs={"autocomplete": "new-password", "minlength": 8, "maxlength": 64}))


def page_size(default):
    return forms.TypedChoiceField(label="Rows", required=False, coerce=int, empty_value=default, initial=default,
                                  choices=[(size, size) for size in PAGE_SIZES])


def check_range(form, low, high, message):
    start, end = form.cleaned_data.get(low), form.cleaned_data.get(high)
    if start is not None and end is not None and start > end:
        form.add_error(None, message)


def past_date(value):
    if value and value >= timezone.localdate():
        raise forms.ValidationError("Date of birth must be in the past")
    return value


# --- Account -----------------------------------------------------------------

class AccountForm(BootstrapForm):
    """What registration and the admin's new-account page have in common."""

    lastName = text("Last name", 100, required=True)
    firstName = text("First name", 100, required=True)
    email = forms.EmailField(label="Email", max_length=254)
    phone = phone()

    def clean_email(self):
        # The email is the login name, so it is unique across both tables.
        value = self.cleaned_data["email"].lower()
        if any(model.objects.filter(email__iexact=value).exists() for model in (Customer, Employee)):
            raise forms.ValidationError("This email is already registered")
        return value

    def check_phone(self, model):
        phone = self.cleaned_data.get("phone")
        if phone and model.objects.filter(phone=phone).exists():
            self.add_error("phone", "This phone number is already registered")


class RegisterForm(AccountForm):
    dateOfBirth = date("Date of birth")
    password = new_password("Password")
    confirmPassword = forms.CharField(label="Confirm password", strip=False, widget=forms.PasswordInput(
        attrs={"autocomplete": "new-password"}))

    def clean_dateOfBirth(self):
        return past_date(self.cleaned_data["dateOfBirth"])

    def clean(self):
        data = super().clean()
        self.check_phone(Customer)
        if "password" in data and data.get("confirmPassword") != data["password"]:
            self.add_error("confirmPassword", "Passwords do not match")
        return data


class ProfileForm(BootstrapForm):
    lastName = text("Last name", 100, required=True)
    firstName = text("First name", 100, required=True)
    phone = phone()
    dateOfBirth = date("Date of birth")

    def __init__(self, *args, account, **kwargs):
        self.account = account
        initial = {"lastName": account.last_name, "firstName": account.first_name, "phone": account.phone}
        if isinstance(account, Customer):
            initial["dateOfBirth"] = account.date_of_birth
        super().__init__(*args, initial=initial, **kwargs)
        if not isinstance(account, Customer):
            del self.fields["dateOfBirth"]

    def clean_phone(self):
        value = self.cleaned_data["phone"]
        if value and type(self.account).objects.filter(phone=value).exclude(pk=self.account.pk).exists():
            raise forms.ValidationError("This phone number is already registered")
        return value

    def clean_dateOfBirth(self):
        return past_date(self.cleaned_data["dateOfBirth"])


class ChangePasswordForm(BootstrapForm):
    currentPassword = forms.CharField(label="Current password", strip=False, widget=forms.PasswordInput(
        attrs={"autocomplete": "current-password"}))
    newPassword = new_password("New password")
    confirmNewPassword = forms.CharField(label="Confirm new password", strip=False, widget=forms.PasswordInput(
        attrs={"autocomplete": "new-password"}))

    def __init__(self, *args, account, **kwargs):
        self.account = account
        super().__init__(*args, **kwargs)

    def clean_currentPassword(self):
        value = self.cleaned_data["currentPassword"]
        if not check_password(value, self.account.password_hash):
            raise forms.ValidationError("Current password is incorrect")
        return value

    def clean_newPassword(self):
        value = self.cleaned_data["newPassword"]
        if check_password(value, self.account.password_hash):
            raise forms.ValidationError("New password must be different from the current one")
        return value

    def clean(self):
        data = super().clean()
        if "newPassword" in data and data.get("confirmNewPassword") != data["newPassword"]:
            self.add_error("confirmNewPassword", "Passwords do not match")
        return data


# --- Admin -------------------------------------------------------------------

class NewAccountForm(AccountForm):
    password = new_password("Initial password")
    role = forms.ChoiceField(
        label="Role", choices=list(ROLE_LABELS.items()), initial="CUSTOMER",
        help_text="Customers are stored in the customer table; Administrators and Managers in the employee table.")

    def clean(self):
        data = super().clean()
        self.check_phone(Customer if data.get("role") == "CUSTOMER" else Employee)
        return data


class UserFilterForm(BootstrapForm):
    keyword = text("Search by name or email", 100)
    role = forms.ChoiceField(label="Role", required=False, choices=[("", "All"), *ROLE_LABELS.items()])
    active = forms.ChoiceField(label="Status", required=False,
                               choices=[("", "All"), ("true", "Active"), ("false", "Locked")])
    createdFrom = date("Created from")
    createdTo = date("Created to")
    sort = forms.ChoiceField(label="Sort by", required=False, choices=[
        ("newest", "Newest"), ("oldest", "Oldest"), ("name", "Name A–Z"), ("email", "Email A–Z")])
    size = page_size(10)

    def clean(self):
        data = super().clean()
        check_range(self, "createdFrom", "createdTo", "Start date must be on or before the end date")
        return data


class AuditFilterForm(BootstrapForm):
    action = forms.ChoiceField(label="Action", required=False,
                               choices=[("", "All"), *((action, action) for action in ACTIONS)])
    entity = text("Entity", 50)
    size = page_size(20)


ReportForm = type("ReportForm", (BootstrapForm,), {  # "from" is a Python keyword
    "categoryId": forms.ModelChoiceField(Category.objects.all(), label="Category", required=False,
                                         empty_label="All categories"),
    "from": date("From"),
    "to": date("To"),
})


# --- Manager -----------------------------------------------------------------

def _order_filter_clean(self):
    data = BootstrapForm.clean(self)
    check_range(self, "from", "to", "Start date must not be after end date")
    check_range(self, "min", "max", "Minimum amount must not exceed maximum amount")
    return data


OrderFilterForm = type("OrderFilterForm", (BootstrapForm,), {
    "status": forms.ChoiceField(label="Status", required=False, choices=[("", "All"), *SalesOrder.STATUS_CHOICES]),
    "from": date("From date"),
    "to": date("To date"),
    "min": forms.DecimalField(label="Min amount (VND)", required=False, min_value=0),
    "max": forms.DecimalField(label="Max amount (VND)", required=False, min_value=0),
    "customer": text("Customer (name/email)", 254),
    "clean": _order_filter_clean,
})


class BookForm(BootstrapForm):
    title = text("Title", 255, required=True)
    isbn = text("ISBN", 17, validators=[RegexValidator(r"^(97[89])?[0-9Xx-]{10,17}\Z", "Invalid ISBN format")])
    subtitle = text("Subtitle", 255)
    categoryId = forms.ModelChoiceField(Category.objects.all(), label="Category", empty_label="Select a category")
    publisherId = forms.ModelChoiceField(Publisher.objects.order_by("name"), label="Publisher",
                                         empty_label="Select a publisher")
    authorIds = forms.ModelMultipleChoiceField(
        Author.objects.all(), label="Authors", widget=forms.SelectMultiple(attrs={"size": 4}),
        help_text="You can select more than one author.")
    publicationDate = date("Publication date")
    edition = text("Edition", 50)
    listPrice = forms.DecimalField(label="Price (VND)", min_value=1, max_digits=12, decimal_places=2,
                                   widget=forms.NumberInput(attrs={"step": "any"}))
    quantityOnHand = forms.IntegerField(label="Stock quantity", min_value=0, max_value=2_000_000_000, initial=0)
    language = text("Language", 50, required=True, initial="Vietnamese")
    pageCount = forms.IntegerField(label="Pages", required=False, min_value=1, max_value=2_000_000_000)
    format = text("Format", 30)
    weightGrams = forms.IntegerField(label="Weight (g)", required=False, min_value=1, max_value=2_000_000_000)
    coverImage = forms.FileField(
        label="Cover image", required=False, help_text="JPEG, PNG or WebP, max 2 MB",
        widget=forms.FileInput(attrs={"accept": "image/jpeg,image/png,image/webp"}))
    description = long_text("Description", 5)

    # Form field -> Book attribute, for the fields that are copied unchanged.
    COLUMNS = {
        "title": "title", "isbn": "isbn", "subtitle": "subtitle", "description": "description",
        "categoryId": "category", "publisherId": "publisher", "publicationDate": "publication_date",
        "edition": "edition", "language": "language", "pageCount": "page_count", "format": "format",
        "listPrice": "list_price", "weightGrams": "weight_grams",
    }

    def __init__(self, *args, book=None, **kwargs):
        self.book = book
        initial = {}
        if book:
            initial = {name: getattr(book, column) for name, column in self.COLUMNS.items()}
            initial["authorIds"] = list(book.bookauthor_set.values_list("author_id", flat=True))
            inventory = BookInventory.objects.filter(book=book).first()
            initial["quantityOnHand"] = inventory.quantity_on_hand if inventory else 0
        super().__init__(*args, initial=initial, **kwargs)

    def clean_isbn(self):
        value = self.cleaned_data["isbn"]
        others = Book.objects.exclude(pk=self.book.pk) if self.book else Book.objects
        if value and others.filter(isbn__iexact=value).exists():
            raise forms.ValidationError("ISBN is already used by another book")
        return value

    def clean_quantityOnHand(self):
        value = self.cleaned_data["quantityOnHand"]
        inventory = BookInventory.objects.filter(book=self.book).first() if self.book else None
        if inventory and value < inventory.quantity_reserved:
            raise forms.ValidationError(f"{inventory.quantity_reserved} copies are reserved")
        return value


class ReferenceForm(BootstrapForm):
    """Base of the category, author and publisher forms; COLUMNS maps fields to attributes."""

    model = None
    COLUMNS = {}

    def __init__(self, *args, instance=None, **kwargs):
        self.instance = instance
        initial = {name: getattr(instance, column) for name, column in self.COLUMNS.items()} if instance else {}
        super().__init__(*args, initial=initial, **kwargs)

    def clean_name(self):
        value = self.cleaned_data["name"]
        same = self.model.objects.filter(name__iexact=value)
        if self.instance:
            same = same.exclude(pk=self.instance.pk)
        if same.exists():
            raise forms.ValidationError(f"{self.model.__name__} name already exists")
        return value

    def save(self):
        instance = self.instance or self.model()
        for name, column in self.COLUMNS.items():
            setattr(instance, column, self.cleaned_data[name])
        instance.save()
        return instance


class CategoryForm(ReferenceForm):
    model = Category
    COLUMNS = {"name": "name", "description": "description", "parentId": "parent"}
    name = text("Name", 100, required=True)
    description = long_text("Description", 3)
    parentId = forms.ModelChoiceField(Category.objects.all(), label="Parent category", required=False,
                                      empty_label="None")

    def clean_parentId(self):
        parent = current = self.cleaned_data["parentId"]
        while current and self.instance:
            if current.pk == self.instance.pk:
                raise forms.ValidationError("A category cannot be placed under itself or its subcategory")
            current = current.parent
        return parent


class AuthorForm(ReferenceForm):
    model = Author
    COLUMNS = {"lastName": "last_name", "firstName": "first_name", "biography": "biography",
               "dateOfBirth": "date_of_birth", "country": "country"}
    lastName = text("Last name", 100, required=True)
    firstName = text("First name", 100, required=True)
    biography = long_text("Biography", 3)
    dateOfBirth = date("Date of birth")
    country = text("Country", 100)


class PublisherForm(ReferenceForm):
    model = Publisher
    COLUMNS = {"name": "name", "email": "email", "phone": "phone", "website": "website",
               "addressLine": "address_line", "city": "city", "country": "country"}
    name = text("Name", 150, required=True)
    email = forms.EmailField(label="Email", max_length=254, required=False, empty_value=None)
    phone = text("Phone", 30)
    website = forms.URLField(
        label="Website", max_length=255, required=False, empty_value=None,
        validators=[RegexValidator(r"^https?://", "Website must start with http:// or https://")])
    addressLine = text("Address", 255)
    city = text("City", 100)
    country = text("Country", 100)
