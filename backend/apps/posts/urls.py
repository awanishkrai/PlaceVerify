from django.urls import path
from .views import (
    AnalyzeView,
    MyApplicationsListView,
    PostApplicationView,
    PostBookmarkView,
    PostDetailView,
    PostListView,
    PostVoteView,
)

urlpatterns = [
    path("analyze", AnalyzeView.as_view(), name="post-analyze"),
    path("posts", PostListView.as_view(), name="post-list"),
    path("posts/<uuid:id>", PostDetailView.as_view(), name="post-detail"),
    path("posts/<uuid:id>/vote", PostVoteView.as_view(), name="post-vote"),
    path("posts/<uuid:id>/bookmark", PostBookmarkView.as_view(), name="post-bookmark"),
    path("posts/<uuid:id>/application", PostApplicationView.as_view(), name="post-application"),
    path("me/applications", MyApplicationsListView.as_view(), name="my-applications"),
]

