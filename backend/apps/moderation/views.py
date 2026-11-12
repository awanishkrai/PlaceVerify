from django.db import transaction
from django.db.models import Q
from django.shortcuts import get_object_or_404
from rest_framework import generics, permissions, status
from rest_framework.response import Response
from drf_spectacular.utils import extend_schema, OpenApiResponse

from django.utils import timezone
from apps.core.permissions import IsModerator
from apps.posts.models import KnownCompany, ModerationLog, Post
from apps.posts.serializers import PostDetailSerializer, PostListSerializer
from .notifications import schedule_verified_drive_notifications
from .serializers import (
    KnownCompanyCreateSerializer,
    ModActionSerializer,
    ModPostUpdateSerializer,
    ModerationLogSerializer,
)


class ModQueueView(generics.ListAPIView):
    """
    Placement-cell moderator queue displaying unverified, suspicious, or reported posts.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]
    serializer_class = PostListSerializer

    def get_queryset(self):
        return (
            Post.objects.select_related("submitter")
            .prefetch_related("votes", "bookmarks")
            .filter(Q(status__in=["pending", "scam"]) | Q(votes__type="report"))
            .distinct()
            .order_by("-created_at")
        )

    @extend_schema(
        summary="List unverified and reported posts for moderation queue",
        responses={200: PostListSerializer(many=True)},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class ModVerifyView(generics.GenericAPIView):
    """
    Officially approve a post as verified by the placement cell.
    Overrides credibility score to 100.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]
    serializer_class = ModActionSerializer

    @extend_schema(
        summary="Mark post as Officially Verified by placement cell",
        request=ModActionSerializer,
        responses={200: PostDetailSerializer},
    )
    def post(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        note = serializer.validated_data.get("note", "")

        with transaction.atomic():
            post.status = "verified"
            post.verdict = "officially_verified"
            post.score = 100
            post.reasons = ["Confirmed directly with corporate HR by the university placement cell."]
            post.advice = "Officially verified college placement drive. Apply before the deadline."
            post.save()

            ModerationLog.objects.create(
                moderator=request.user,
                post=post,
                action="verify",
                note=note or "Officially verified placement drive.",
            )

            schedule_verified_drive_notifications(post.id, request.user.id)

        return Response(
            PostDetailSerializer(post, context={"request": request}).data,
            status=status.HTTP_200_OK,
        )


class ModMarkScamView(generics.GenericAPIView):
    """
    Mark post as confirmed scam. Adds signature to known scam campaign simhashes.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]
    serializer_class = ModActionSerializer

    @extend_schema(
        summary="Confirm post as fraudulent scam",
        request=ModActionSerializer,
        responses={200: PostDetailSerializer},
    )
    def post(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        note = serializer.validated_data.get("note", "")

        with transaction.atomic():
            post.status = "scam"
            post.verdict = "likely_scam"
            post.score = 5
            post.reasons = ["Flagged as a fraudulent recruitment scheme by placement cell moderators."]
            post.advice = "DO NOT APPLY. This posting has been confirmed as a scam."
            post.save()

            ModerationLog.objects.create(
                moderator=request.user,
                post=post,
                action="mark_scam",
                note=note or "Marked as confirmed fraudulent placement scheme.",
            )

        return Response(
            PostDetailSerializer(post, context={"request": request}).data,
            status=status.HTTP_200_OK,
        )


class ModPostUpdateView(generics.GenericAPIView):
    """
    Edit extracted structured metadata (role, ctc, deadline, links) for accuracy.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]
    serializer_class = ModPostUpdateSerializer

    @extend_schema(
        summary="Update structured fields of a post",
        request=ModPostUpdateSerializer,
        responses={200: PostDetailSerializer},
    )
    def patch(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)

        extracted_updates = serializer.validated_data.get("extracted")
        deadline = serializer.validated_data.get("deadline")
        note = serializer.validated_data.get("note", "")

        with transaction.atomic():
            if extracted_updates:
                current = post.extracted
                current.update(extracted_updates)
                post.extracted = current

            if "deadline" in serializer.validated_data:
                post.deadline = deadline

            post.save()

            ModerationLog.objects.create(
                moderator=request.user,
                post=post,
                action="edit_fields",
                note=note or "Updated metadata fields.",
            )

        return Response(
            PostDetailSerializer(post, context={"request": request}).data,
            status=status.HTTP_200_OK,
        )


class ModCompanyCreateView(generics.ListCreateAPIView):
    """
    List or add verified official company names and domains in the known recruiter database.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]
    serializer_class = KnownCompanyCreateSerializer
    queryset = KnownCompany.objects.all().order_by("name")

    @extend_schema(
        summary="List verified corporate domains",
        responses={200: KnownCompanyCreateSerializer(many=True)},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)

    @extend_schema(
        summary="Register new verified corporate domain",
        request=KnownCompanyCreateSerializer,
        responses={201: KnownCompanyCreateSerializer},
    )
    def post(self, request, *args, **kwargs):
        return super().post(request, *args, **kwargs)


class ModAuditLogView(generics.ListAPIView):
    """
    Audit log of moderation decisions and revisions.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]
    serializer_class = ModerationLogSerializer
    queryset = ModerationLog.objects.select_related("moderator", "post").order_by("-created_at")[:100]

    @extend_schema(
        summary="View recent moderation audit logs",
        responses={200: ModerationLogSerializer(many=True)},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class ModStatsView(generics.GenericAPIView):
    """
    Placement-cell dashboard aggregate metrics and recent audit actions.
    """
    permission_classes = [permissions.IsAuthenticated, IsModerator]

    @extend_schema(
        summary="Get moderation overview statistics",
        responses={200: OpenApiResponse(description="Dashboard metrics summary")},
    )
    def get(self, request, *args, **kwargs):
        today = timezone.now().date()
        recent_logs = ModerationLog.objects.select_related("moderator", "post").order_by("-created_at")[:10]
        data = {
            "total_posts": Post.objects.count(),
            "pending_queue": Post.objects.filter(status="pending").count(),
            "verified_today": Post.objects.filter(status="verified", created_at__date=today).count(),
            "scams_flagged": Post.objects.filter(status="scam").count(),
            "recent_activity": ModerationLogSerializer(recent_logs, many=True).data,
        }
        return Response(data, status=status.HTTP_200_OK)

