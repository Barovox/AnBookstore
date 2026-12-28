from django.shortcuts import redirect

from .models import Customer, Employee


class SecurityHeadersMiddleware:
    def __init__(self, get_response):
        self.get_response = get_response

    def __call__(self, request):
        response = self.get_response(request)
        response["Content-Security-Policy"] = (
            "default-src 'self'; script-src 'self' https://cdn.jsdelivr.net; "
            "style-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net; "
            "font-src 'self' https://cdn.jsdelivr.net; img-src 'self' data:; "
            "connect-src 'self' https://cdn.jsdelivr.net; frame-ancestors 'none'; form-action 'self'"
        )
        response["X-Content-Type-Options"] = "nosniff"
        return response


class AccountStatusMiddleware:
    def __init__(self, get_response):
        self.get_response = get_response

    def __call__(self, request):
        if request.session.get("account_id"):
            model = Customer if request.session.get("account_type") == "CUSTOMER" else Employee
            account = model.objects.filter(pk=request.session["account_id"]).first()
            if not account or not account.is_active:
                request.session.flush()
                return redirect("/login?error=disabled")
            if request.session.get("account_type") == "EMPLOYEE":
                if request.session.get("role") != account.role:
                    request.session.flush()
                    return redirect("/login?error=roleChanged")
        return self.get_response(request)
