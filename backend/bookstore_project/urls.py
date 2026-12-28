from django.contrib import admin
from django.urls import include, path

urlpatterns = [
    path("django-admin/", admin.site.urls),
    path("", include("store.urls")),
]

handler403 = "store.views.forbidden"
handler404 = "store.views.not_found"
handler500 = "store.views.server_error"
