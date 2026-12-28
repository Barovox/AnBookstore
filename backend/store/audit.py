from .models import AuditLog

ACTIONS = ("CREATE", "UPDATE", "DELETE", "STATUS")


def audit(request, action, entity, entity_id):
    """Record who did what; the actor is the signed-in account, or the system without a request."""
    actor = {}
    if request:
        column = "customer_id" if request.session["account_type"] == "CUSTOMER" else "employee_id"
        actor[column] = request.session["account_id"]
    AuditLog.objects.create(action=action, entity_name=entity, entity_id=entity_id, **actor)
