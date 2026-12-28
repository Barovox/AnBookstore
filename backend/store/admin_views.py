from datetime import timedelta
from io import BytesIO

from django.contrib import messages
from django.db import transaction
from django.db.models import Q
from django.http import Http404, HttpResponse
from django.shortcuts import get_object_or_404, redirect, render
from django.utils import timezone
from django.views.decorators.http import require_POST
from openpyxl import Workbook
from openpyxl.styles import Font

from .audit import audit
from .auth import hash_password, role_required
from .forms import EMPLOYEE_ROLES, ROLE_LABELS, AuditFilterForm, NewAccountForm, ReportForm, UserFilterForm
from .manager_views import midnight
from .models import AccountView, AuditLog, Customer, Employee, LoginLock
from .reports import category_sales, low_stock
from .views import paginate

admin_only = role_required("ADMIN")

USER_SORTS = {"": ("-created_at", "-key"), "newest": ("-created_at", "-key"), "oldest": ("created_at", "key"),
              "name": ("full_name", "email"), "email": ("email",)}


def with_defaults(request, **defaults):
    """Query parameters, with defaults for the missing or empty ones, so the form shows them."""
    data = request.GET.copy()
    for name, value in defaults.items():
        if not data.get(name):
            data[name] = value
    return data


def is_self(request, employee_id):
    return request.session["account_type"] == "EMPLOYEE" and request.session["account_id"] == employee_id


# --- Users -------------------------------------------------------------------

@admin_only
def users(request):
    form = UserFilterForm(with_defaults(request, sort="newest", size=10))
    if not form.is_valid():
        return render(request, "error.html", {"error": form.first_error()}, status=400)
    filters = form.cleaned_data
    items = AccountView.objects.order_by(*USER_SORTS[filters["sort"]])
    if filters["keyword"]:
        items = items.filter(Q(full_name__icontains=filters["keyword"]) | Q(email__icontains=filters["keyword"]))
    if filters["role"]:
        items = items.filter(role=filters["role"])
    if filters["active"]:
        items = items.filter(is_active=filters["active"] == "true")
    if filters["createdFrom"]:
        items = items.filter(created_at__gte=midnight(filters["createdFrom"]))
    if filters["createdTo"]:
        items = items.filter(created_at__lt=midnight(filters["createdTo"] + timedelta(days=1)))
    page = paginate(request, items, filters["size"])
    now = timezone.now()
    for user in page:
        user.role_label = ROLE_LABELS[user.role]
        user.is_self = user.account_type == "EMPLOYEE" and is_self(request, user.account_id)
        user.temporarily_locked = bool(user.locked_until and user.locked_until > now)
    return render(request, "admin/users/list.html", {
        "form": form, "users": page, "employee_roles": EMPLOYEE_ROLES})


@admin_only
def user_new(request):
    form = NewAccountForm(request.POST or None)
    if form.is_valid():
        data = form.cleaned_data
        fields = {"last_name": data["lastName"], "first_name": data["firstName"], "email": data["email"],
                  "phone": data["phone"], "password_hash": hash_password(data["password"])}
        with transaction.atomic():
            if data["role"] == "CUSTOMER":
                account = Customer.objects.create(**fields)
            else:
                account = Employee.objects.create(role=data["role"], **fields)
            audit(request, "CREATE", type(account).__name__, account.pk)
        messages.success(request, f"Created account {account.email}")
        return redirect("admin_users")
    return render(request, "admin/users/form.html", {"form": form})


@admin_only
@require_POST
@transaction.atomic
def user_lock(request, account_type, account_id):
    """Lock an active account, unlock a locked one."""
    model = {"customer": Customer, "employee": Employee}.get(account_type)
    if not model:
        raise Http404
    account = get_object_or_404(model.objects.select_for_update(), pk=account_id)
    if model is Employee and is_self(request, account.pk):
        messages.error(request, "You cannot lock your own account")
        return redirect("admin_users")
    account.is_active = not account.is_active
    account.save(update_fields=["is_active", "updated_at"])
    if account.is_active:
        LoginLock.objects.filter(email__iexact=account.email).delete()
    audit(request, "STATUS", model.__name__, account.pk)
    messages.success(request, f"{'Unlocked' if account.is_active else 'Locked'} account {account.email}")
    return redirect("admin_users")


@admin_only
@require_POST
def employee_role(request, employee_id):
    employee = get_object_or_404(Employee, pk=employee_id)
    role = request.POST.get("role")
    if role not in dict(EMPLOYEE_ROLES):
        messages.error(request, "Employees can only be Administrator or Manager")
    elif is_self(request, employee.pk):
        messages.error(request, "You cannot change your own role")
    else:
        employee.role = role
        employee.save(update_fields=["role", "updated_at"])
        audit(request, "UPDATE", "Employee", employee.pk)
        messages.success(request, f"Changed the role of {employee.email} to {ROLE_LABELS[role]}")
    return redirect("admin_users")


# --- Audit log ---------------------------------------------------------------

@admin_only
def audit_log(request):
    form = AuditFilterForm(with_defaults(request, size=20))
    if not form.is_valid():
        return render(request, "error.html", {"error": form.first_error()}, status=400)
    filters = form.cleaned_data
    items = AuditLog.objects.select_related("employee", "customer").order_by("-created_at", "-pk")
    if filters["action"]:
        items = items.filter(action=filters["action"])
    if filters["entity"]:
        items = items.filter(entity_name__iexact=filters["entity"])
    return render(request, "admin/audit.html", {"form": form, "logs": paginate(request, items, filters["size"])})


# --- Reports -----------------------------------------------------------------

def report_form(request):
    today = timezone.localdate()
    return ReportForm(with_defaults(request, **{
        "from": (today - timedelta(days=30)).isoformat(), "to": today.isoformat()}))


def report_error(form):
    if not form.is_valid():
        return form.first_error()
    if form.cleaned_data["from"] > form.cleaned_data["to"]:
        return "Start date must be on or before the end date"
    return None


@admin_only
def reports(request):
    form = report_form(request)
    error = report_error(form)
    if error:
        return render(request, "error.html", {"error": error}, status=400)
    filters = form.cleaned_data
    rows = category_sales(filters["from"], filters["to"], filters["categoryId"])
    by_units = sorted(rows, key=lambda row: row["units"])
    return render(request, "admin/reports.html", {
        "form": form, "filters": filters, "rows": rows,
        "best_selling": by_units[::-1][:5], "slow_selling": by_units[:5],
        "total_units": sum(row["units"] for row in rows),
        "total_revenue": sum(row["revenue"] for row in rows),
        "low_stock": low_stock(),
    })


@admin_only
def reports_export(request):
    form = report_form(request)
    error = report_error(form)
    if error:
        return render(request, "error.html", {"error": error}, status=400)
    start, end = form.cleaned_data["from"], form.cleaned_data["to"]
    rows = category_sales(start, end, form.cleaned_data["categoryId"])

    workbook = Workbook()
    sheet = workbook.active
    sheet.title = "Sales by category"
    sheet.append([f"SALES BY CATEGORY ({start} to {end})"])
    sheet.append([])
    sheet.append(["No.", "Category", "Units sold", "Revenue (VND)"])
    for number, row in enumerate(rows, 1):
        sheet.append([number, None, row["units"], row["revenue"]])
        name = sheet.cell(sheet.max_row, 2, row["categoryName"])
        name.data_type = "s"  # a name starting with "=" must stay text, not become a formula
    if rows:
        last = sheet.max_row
        sheet.append([None, "Total", f"=SUM(C4:C{last})", f"=SUM(D4:D{last})"])
        sheet.cell(sheet.max_row, 2).font = Font(bold=True)
    for cell in [*sheet[1], *sheet[3]]:
        cell.font = Font(bold=True)
    for cells in sheet.iter_rows(min_row=4, min_col=3, max_col=4):
        for cell in cells:
            cell.number_format = "#,##0"
    for column, width in zip("ABCD", (6, 30, 16, 20)):
        sheet.column_dimensions[column].width = width

    output = BytesIO()
    workbook.save(output)
    response = HttpResponse(output.getvalue(), content_type=(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
    response["Content-Disposition"] = f'attachment; filename="bao-cao-the-loai_{start}_{end}.xlsx"'
    return response
