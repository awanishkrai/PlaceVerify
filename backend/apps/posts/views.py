from datetime import datetime, timezone
import logging
from django.db import transaction
from django.shortcuts import get_object_or_404
from rest_framework import generics, permissions, status
from rest_framework.exceptions import ValidationError
from rest_framework.response import Response
from drf_spectacular.utils import extend_schema, OpenApiResponse

from apps.analyzer.pipeline import AnalysisPipeline
from apps.core.throttling import SubmissionRateThrottle
from .filters import PostFilter
from .models import ApplicationTracker, Bookmark, Post, Vote
from .serializers import (
    AnalyzeRequestSerializer,
    ApplicationTrackerSerializer,
    ApplicationUpsertSerializer,
    PostDetailSerializer,
    PostListSerializer,
    VoteRequestSerializer,
)

logger = logging.getLogger(__name__)


class AnalyzeView(generics.CreateAPIView):
    """
    Submit and analyze a placement notice or OCR snippet.
    Executes PII scrubbing, AI extraction, deterministic rule checks,
    and hybrid credibility scoring.
    """
    serializer_class = AnalyzeRequestSerializer
    permission_classes = [permissions.IsAuthenticatedOrReadOnly]
    throttle_classes = [SubmissionRateThrottle]

    @extend_schema(
        summary="Analyze placement text/notice for credibility",
        request=AnalyzeRequestSerializer,
        responses={201: PostDetailSerializer},
    )
    def post(self, request, *args, **kwargs):
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)

        text = serializer.validated_data["text"]
        source_type = serializer.validated_data.get("source_type", "paste")
        image_hash = serializer.validated_data.get("image_hash", None)

        # Retrieve existing scam campaign simhashes to detect duplicates
        known_scams = list(
            Post.objects.filter(status="scam")
            .exclude(simhash="")
            .values_list("simhash", flat=True)[:100]
        )

        pipeline = AnalysisPipeline()
        result = pipeline.run(
            raw_text=text,
            source_type=source_type,
            known_scam_simhashes=known_scams,
            corroboration_count=0,
            is_mod_verified=False,
        )

        # Parse deadline into DateTimeField if provided
        deadline_dt = None
        if result.extracted.deadline:
            try:
                deadline_dt = datetime.fromisoformat(
                    result.extracted.deadline.replace("Z", "+00:00")
                )
                if deadline_dt.tzinfo is None:
                    deadline_dt = deadline_dt.replace(tzinfo=timezone.utc)
            except Exception:
                pass

        submitter = request.user if request.user.is_authenticated else None

        post = Post.objects.create(
            submitter=submitter,
            raw_text=text,
            source_type=source_type,
            image_hash=image_hash,
            extracted=result.extracted.model_dump(),
            rule_signals=[s.model_dump() for s in result.rule_signals],
            score=result.final_score,
            verdict=result.verdict,
            reasons=result.reasons,
            advice=result.advice,
            status=result.status,
            simhash=result.simhash,
            deadline=deadline_dt,
            is_ai_fallback=result.is_ai_fallback,
        )

        response_serializer = PostDetailSerializer(post, context={"request": request})
        return Response(response_serializer.data, status=status.HTTP_201_CREATED)


class PostListView(generics.ListAPIView):
    """
    Feed of placement drives with multi-criteria filtering, ranking, and search.
    """
    serializer_class = PostListSerializer
    permission_classes = [permissions.AllowAny]
    filterset_class = PostFilter

    def get_queryset(self):
        # Default sort: active drives sorted by deadline, then newest
        return (
            Post.objects.select_related("submitter")
            .prefetch_related("votes", "bookmarks")
            .all()
            .order_by("-created_at")
        )

    @extend_schema(
        summary="List placement drives feed",
        description="Filter by verdict, branch, batch, min_cgpa, type (intern/full_time), and query.",
        responses={200: PostListSerializer(many=True)},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class PostDetailView(generics.RetrieveAPIView):
    """
    Retrieve single placement drive post by ID with full signal breakdown.
    """
    queryset = Post.objects.select_related("submitter").prefetch_related("votes", "bookmarks")
    serializer_class = PostDetailSerializer
    permission_classes = [permissions.AllowAny]
    lookup_field = "id"

    @extend_schema(
        summary="Get post details with explainability signals",
        responses={200: PostDetailSerializer},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class PostVoteView(generics.GenericAPIView):
    """
    Confirm real or report scam on a placement post (1 vote per user).
    """
    serializer_class = VoteRequestSerializer
    permission_classes = [permissions.IsAuthenticated]

    @extend_schema(
        summary="Vote to confirm or report a drive",
        request=VoteRequestSerializer,
        responses={200: OpenApiResponse(description="Vote recorded successfully")},
    )
    def post(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)

        vote_type = serializer.validated_data["type"]

        with transaction.atomic():
            vote, created = Vote.objects.update_or_create(
                user=request.user,
                post=post,
                defaults={"type": vote_type},
            )

            # Recalculate corroboration impact
            confirms = post.votes.filter(type="confirm").count()
            reports = post.votes.filter(type="report").count()

            # If community overwhelmingly reports scam (e.g. >= 5 reports and 3x confirms), flag status
            if reports >= 5 and reports > (confirms * 2):
                if post.status != "verified":
                    post.status = "scam"
                    post.verdict = "likely_scam"
                    post.score = min(post.score, 30)
                    post.save(update_fields=["status", "verdict", "score"])

        return Response(
            {
                "user_vote": vote.type,
                "confirm_count": post.confirm_votes_count,
                "report_count": post.report_votes_count,
            },
            status=status.HTTP_200_OK,
        )


class PostBookmarkView(generics.GenericAPIView):
    """
    Save or remove a drive from user's personal bookmarks.
    """
    permission_classes = [permissions.IsAuthenticated]

    @extend_schema(
        summary="Bookmark a placement post",
        responses={200: OpenApiResponse(description="Post bookmarked")},
    )
    def post(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        with transaction.atomic():
            Bookmark.objects.get_or_create(user=request.user, post=post)
            ApplicationTracker.objects.get_or_create(
                user=request.user,
                post=post,
                defaults={"status": "saved"},
            )
        return Response({"is_bookmarked": True}, status=status.HTTP_200_OK)

    @extend_schema(
        summary="Remove bookmark from a placement post",
        responses={200: OpenApiResponse(description="Bookmark removed")},
    )
    def delete(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        with transaction.atomic():
            Bookmark.objects.filter(user=request.user, post=post).delete()
            ApplicationTracker.objects.filter(user=request.user, post=post).delete()
        return Response({"is_bookmarked": False}, status=status.HTTP_200_OK)


class MyApplicationsListView(generics.ListAPIView):
    """
    List the authenticated student's tracked applications, optionally filtered by status.
    """
    serializer_class = ApplicationTrackerSerializer
    permission_classes = [permissions.IsAuthenticated]

    def get_queryset(self):
        queryset = ApplicationTracker.objects.select_related("post").filter(user=self.request.user)
        status_param = self.request.query_params.get("status")
        if status_param:
            normalized = status_param.strip().lower()
            valid_statuses = {choice[0] for choice in ApplicationTracker.STATUS_CHOICES}
            if normalized not in valid_statuses:
                raise ValidationError(
                    {"status": f"Invalid status '{status_param}'. Must be one of: {', '.join(sorted(valid_statuses))}."}
                )
            queryset = queryset.filter(status=normalized)
        return queryset.order_by("-updated_at")

    @extend_schema(
        summary="List authenticated student's tracked applications",
        responses={200: ApplicationTrackerSerializer(many=True)},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)


class PostApplicationView(generics.GenericAPIView):
    """
    Create, update, or remove an application tracker entry for a placement post.
    """
    serializer_class = ApplicationUpsertSerializer
    permission_classes = [permissions.IsAuthenticated]

    @extend_schema(
        summary="Create or update application tracker status and note for a post",
        request=ApplicationUpsertSerializer,
        responses={200: ApplicationTrackerSerializer},
    )
    def put(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)

        app_status = serializer.validated_data["status"]
        note = serializer.validated_data.get("note", "")

        with transaction.atomic():
            entry, _ = ApplicationTracker.objects.update_or_create(
                user=request.user,
                post=post,
                defaults={"status": app_status, "note": note},
            )
            # Keep Bookmark unified with Tracker so Saved tab stays consistent
            Bookmark.objects.get_or_create(user=request.user, post=post)

        return Response(ApplicationTrackerSerializer(entry).data, status=status.HTTP_200_OK)

    @extend_schema(
        summary="Remove post from application tracker",
        responses={200: OpenApiResponse(description="Tracker entry deleted")},
    )
    def delete(self, request, id, *args, **kwargs):
        post = get_object_or_404(Post, id=id)
        with transaction.atomic():
            ApplicationTracker.objects.filter(user=request.user, post=post).delete()
            Bookmark.objects.filter(user=request.user, post=post).delete()
        return Response({"deleted": True}, status=status.HTTP_200_OK)

