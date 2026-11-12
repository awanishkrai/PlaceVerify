from django.urls import path
from .views import (
    ModAuditLogView,
    ModCompanyCreateView,
    ModMarkScamView,
    ModPostUpdateView,
    ModQueueView,
    ModStatsView,
    ModVerifyView,
)

urlpatterns = [
    path("stats", ModStatsView.as_view(), name="mod-stats"),
    path("queue", ModQueueView.as_view(), name="mod-queue"),
    path("posts/<uuid:id>/verify", ModVerifyView.as_view(), name="mod-verify"),
    path("posts/<uuid:id>/scam", ModMarkScamView.as_view(), name="mod-scam"),
    path("posts/<uuid:id>", ModPostUpdateView.as_view(), name="mod-post-update"),
    path("companies", ModCompanyCreateView.as_view(), name="mod-company-create"),
    path("audit-logs", ModAuditLogView.as_view(), name="mod-audit-logs"),
]

