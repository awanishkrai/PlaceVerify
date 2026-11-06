from django.urls import path
from .views import UserProfileView, FCMTokenUpdateView

urlpatterns = [
    path("me", UserProfileView.as_view(), name="user-profile"),
    path("me/fcm-token", FCMTokenUpdateView.as_view(), name="user-fcm-token"),
]

