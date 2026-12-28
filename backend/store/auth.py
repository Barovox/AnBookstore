from functools import wraps

import bcrypt
from django.core.exceptions import PermissionDenied
from django.shortcuts import redirect


def hash_password(password):
    return bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")


def check_password(password, password_hash):
    if not password_hash:
        return False
    try:
        return bcrypt.checkpw(password.encode("utf-8"), password_hash.encode("utf-8"))
    except ValueError:
        return False


def role_required(*roles):
    def decorator(view):
        @wraps(view)
        def wrapped(request, *args, **kwargs):
            role = request.session.get("role")
            if not role:
                return redirect("/login")
            if role not in roles:
                raise PermissionDenied
            return view(request, *args, **kwargs)
        return wrapped
    return decorator


login_required = role_required("CUSTOMER", "MANAGER", "ADMIN")
