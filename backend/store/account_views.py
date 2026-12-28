from django.contrib import messages
from django.shortcuts import redirect, render

from .audit import audit
from .auth import hash_password, login_required
from .forms import ROLE_LABELS, ChangePasswordForm, ProfileForm
from .models import Customer, Employee


def current_account(request):
    # AccountStatusMiddleware has already checked that it exists and is active.
    model = Customer if request.session["account_type"] == "CUSTOMER" else Employee
    return model.objects.get(pk=request.session["account_id"])


@login_required
def profile(request):
    account = current_account(request)
    form = ProfileForm(request.POST or None, account=account)
    if form.is_valid():
        data = form.cleaned_data
        account.last_name, account.first_name, account.phone = data["lastName"], data["firstName"], data["phone"]
        if isinstance(account, Customer):
            account.date_of_birth = data["dateOfBirth"]
        account.save()
        request.session["full_name"] = account.full_name
        audit(request, "UPDATE", type(account).__name__, account.pk)
        messages.success(request, "Profile updated.")
        return redirect("profile")
    return render(request, "profile/index.html", {
        "form": form, "account": account, "role": ROLE_LABELS[request.session["role"]]})


@login_required
def password(request):
    account = current_account(request)
    form = ChangePasswordForm(request.POST or None, account=account)
    if form.is_valid():
        account.password_hash = hash_password(form.cleaned_data["newPassword"])
        account.save(update_fields=["password_hash", "updated_at"])
        audit(request, "UPDATE", type(account).__name__, account.pk)
        messages.success(request, "Password changed.")
        return redirect("profile")
    return render(request, "profile/password.html", {"form": form})
