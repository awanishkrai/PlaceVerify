import uuid
from django.db import models
from django.contrib.auth.models import AbstractUser


class User(AbstractUser):
    """
    User model integrated with Firebase Authentication and student academic profile.
    """
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    firebase_uid = models.CharField(max_length=128, unique=True, db_index=True)
    email = models.EmailField(unique=True)

    # Academic & Profile Personalization
    branch = models.CharField(max_length=64, blank=True, default="")
    batch = models.IntegerField(null=True, blank=True, help_text="Graduation year (e.g. 2025)")
    cgpa = models.DecimalField(
        max_digits=4,
        decimal_places=2,
        null=True,
        blank=True,
        help_text="Current cumulative CGPA (0.00 - 10.00)",
    )
    skills = models.JSONField(default=list, blank=True, help_text="List of technical skills")

    # Roles and notifications
    is_moderator = models.BooleanField(
        default=False,
        help_text="Designates whether this user has placement-cell moderation permissions.",
    )
    notify_new_drives = models.BooleanField(
        default=True,
        help_text="Whether the user wants push alerts when matching drives are verified.",
    )
    fcm_token = models.CharField(
        max_length=255,
        blank=True,
        default="",
        help_text="Firebase Cloud Messaging device token for push notifications.",
    )

    USERNAME_FIELD = "email"
    REQUIRED_FIELDS = ["username"]

    class Meta:
        db_table = "users"
        verbose_name = "User"
        verbose_name_plural = "Users"

    def __str__(self):
        return f"{self.email} ({'Moderator' if self.is_moderator else 'Student'})"

