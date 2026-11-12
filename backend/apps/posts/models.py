import uuid
from django.db import models
from django.conf import settings


class Post(models.Model):
    SOURCE_TYPES = [
        ("paste", "Direct Paste"),
        ("screenshot", "Screenshot OCR"),
        ("share", "Android Share Sheet"),
    ]

    VERDICT_CHOICES = [
        ("likely_genuine", "Likely Genuine"),
        ("unverified", "Unverified"),
        ("suspicious", "Suspicious"),
        ("likely_scam", "Likely Scam"),
        ("officially_verified", "Officially Verified"),
    ]

    STATUS_CHOICES = [
        ("pending", "Pending Review"),
        ("verified", "Officially Verified"),
        ("scam", "Confirmed Scam"),
        ("expired", "Application Expired"),
    ]

    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    submitter = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.SET_NULL,
        null=True,
        blank=True,
        related_name="submitted_posts",
    )
    raw_text = models.TextField(help_text="Sanitized notice content without candidate PII")
    source_type = models.CharField(max_length=16, choices=SOURCE_TYPES, default="paste")
    image_hash = models.CharField(max_length=64, null=True, blank=True)

    # AI & Rule Engine artifacts
    extracted = models.JSONField(
        default=dict,
        help_text="Extracted structured metadata (company, role, ctc, eligibility, deadline, etc.)",
    )
    rule_signals = models.JSONField(
        default=list,
        help_text="List of triggered explainable credibility signals",
    )
    score = models.IntegerField(default=50, help_text="Credibility index from 0 to 100")
    verdict = models.CharField(max_length=32, choices=VERDICT_CHOICES, default="unverified")
    reasons = models.JSONField(default=list, help_text="Up to 4 plain-English reasons for the verdict")
    advice = models.CharField(max_length=255, blank=True, default="")
    status = models.CharField(max_length=16, choices=STATUS_CHOICES, default="pending", db_index=True)
    simhash = models.CharField(max_length=32, db_index=True)
    deadline = models.DateTimeField(null=True, blank=True, db_index=True)
    is_ai_fallback = models.BooleanField(default=False)
    created_at = models.DateTimeField(auto_now_add=True, db_index=True)

    class Meta:
        db_table = "posts"
        ordering = ["-created_at"]
        indexes = [
            models.Index(fields=["status", "-deadline"]),
            models.Index(fields=["verdict", "-created_at"]),
        ]

    def __str__(self):
        comp = self.extracted.get("company") or "Unknown Company"
        role = self.extracted.get("role") or "Placement Notice"
        return f"{comp} - {role} ({self.get_verdict_display()}) [{self.score}/100]"

    @property
    def confirm_votes_count(self) -> int:
        return self.votes.filter(type="confirm").count()

    @property
    def report_votes_count(self) -> int:
        return self.votes.filter(type="report").count()


class Vote(models.Model):
    VOTE_TYPES = [
        ("confirm", "Confirm Real"),
        ("report", "Report Scam"),
    ]

    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="votes")
    post = models.ForeignKey(Post, on_delete=models.CASCADE, related_name="votes")
    type = models.CharField(max_length=16, choices=VOTE_TYPES)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        db_table = "votes"
        unique_together = ("user", "post")

    def __str__(self):
        return f"{self.user} voted {self.type} on {self.post_id}"


class Bookmark(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="bookmarks")
    post = models.ForeignKey(Post, on_delete=models.CASCADE, related_name="bookmarks")
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        db_table = "bookmarks"
        unique_together = ("user", "post")

    def __str__(self):
        return f"{self.user} bookmarked {self.post_id}"


class ApplicationTracker(models.Model):
    STATUS_CHOICES = [
        ("saved", "Saved"),
        ("applied", "Applied"),
        ("interview", "Interview"),
        ("offer", "Offer"),
        ("rejected", "Rejected"),
    ]

    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name="applications",
    )
    post = models.ForeignKey(
        Post,
        on_delete=models.CASCADE,
        related_name="applications",
    )
    status = models.CharField(max_length=16, choices=STATUS_CHOICES, default="saved")
    note = models.TextField(max_length=500, blank=True, default="")
    updated_at = models.DateTimeField(auto_now=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        db_table = "application_trackers"
        unique_together = ("user", "post")
        ordering = ["-updated_at"]
        indexes = [
            models.Index(fields=["user", "status"]),
        ]

    def __str__(self):
        return f"{self.user} - {self.post_id} ({self.status})"


class KnownCompany(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    name = models.CharField(max_length=255, unique=True)
    official_domains = models.JSONField(default=list, help_text="List of official domains (e.g. ['tcs.com'])")
    aliases = models.JSONField(default=list, help_text="Common abbreviations and alternate names (e.g. ['TCS'])")
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        db_table = "known_companies"
        verbose_name_plural = "Known companies"

    def __str__(self):
        return self.name


class ModerationLog(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    moderator = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name="moderation_logs",
    )
    post = models.ForeignKey(Post, on_delete=models.CASCADE, related_name="moderation_logs")
    action = models.CharField(max_length=64, help_text="Action taken (verify, mark_scam, edit_fields, etc.)")
    note = models.TextField(blank=True, default="")
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        db_table = "moderation_logs"
        ordering = ["-created_at"]

    def __str__(self):
        return f"{self.moderator} {self.action} on post {self.post_id} at {self.created_at}"

