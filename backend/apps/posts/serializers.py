from rest_framework import serializers
from .models import ApplicationTracker, Post, Vote, Bookmark, KnownCompany


class AnalyzeRequestSerializer(serializers.Serializer):
    text = serializers.CharField(
        required=True,
        min_length=10,
        help_text="Forwarded text or OCR output from placement notification",
    )
    source_type = serializers.ChoiceField(
        choices=["paste", "screenshot", "share"],
        default="paste",
        help_text="Origin of the submission",
    )
    image_hash = serializers.CharField(
        required=False,
        allow_blank=True,
        max_length=64,
        help_text="Optional perceptual/SHA256 hash of screenshot if user opted in",
    )


class VoteRequestSerializer(serializers.Serializer):
    type = serializers.ChoiceField(choices=["confirm", "report"], required=True)


class PostListSerializer(serializers.ModelSerializer):
    confirm_count = serializers.IntegerField(source="confirm_votes_count", read_only=True)
    report_count = serializers.IntegerField(source="report_votes_count", read_only=True)
    user_vote = serializers.SerializerMethodField()
    is_bookmarked = serializers.SerializerMethodField()
    user_eligible = serializers.SerializerMethodField()

    class Meta:
        model = Post
        fields = [
            "id",
            "source_type",
            "score",
            "verdict",
            "status",
            "reasons",
            "advice",
            "extracted",
            "deadline",
            "is_ai_fallback",
            "created_at",
            "confirm_count",
            "report_count",
            "user_vote",
            "is_bookmarked",
            "user_eligible",
        ]

    def get_user_vote(self, obj):
        request = self.context.get("request")
        if request and request.user.is_authenticated:
            vote = obj.votes.filter(user=request.user).first()
            return vote.type if vote else None
        return None

    def get_is_bookmarked(self, obj):
        request = self.context.get("request")
        if request and request.user.is_authenticated:
            return (
                obj.bookmarks.filter(user=request.user).exists()
                or obj.applications.filter(user=request.user).exists()
            )
        return False

    def get_user_eligible(self, obj):
        request = self.context.get("request")
        if not request or not request.user.is_authenticated:
            return None

        user = request.user
        elig = obj.extracted.get("eligibility")
        if not elig or not isinstance(elig, dict):
            return True

        # Check CGPA
        min_cgpa = elig.get("min_cgpa")
        if min_cgpa is not None and user.cgpa is not None:
            if float(user.cgpa) < float(min_cgpa):
                return False

        # Check Batch
        batches = elig.get("batches")
        if batches and user.batch is not None:
            if user.batch not in batches:
                return False

        # Check Branch
        branches = elig.get("branches")
        if branches and user.branch:
            user_b = user.branch.upper().strip()
            # Loose matching across branch abbreviations
            match = any(user_b in b.upper() or b.upper() in user_b for b in branches)
            if not match:
                return False

        return True


class PostDetailSerializer(PostListSerializer):
    class Meta(PostListSerializer.Meta):
        fields = PostListSerializer.Meta.fields + [
            "raw_text",
            "rule_signals",
            "simhash",
        ]


class KnownCompanySerializer(serializers.ModelSerializer):
    class Meta:
        model = KnownCompany
        fields = ["id", "name", "official_domains", "aliases", "created_at"]


class ApplicationUpsertSerializer(serializers.Serializer):
    status = serializers.ChoiceField(
        choices=[choice[0] for choice in ApplicationTracker.STATUS_CHOICES],
        required=True,
    )
    note = serializers.CharField(
        required=False,
        allow_blank=True,
        max_length=500,
        default="",
    )


class ApplicationTrackerSerializer(serializers.ModelSerializer):
    post_id = serializers.UUIDField(source="post.id", read_only=True)
    post_summary = serializers.SerializerMethodField()

    class Meta:
        model = ApplicationTracker
        fields = [
            "id",
            "post_id",
            "status",
            "note",
            "updated_at",
            "created_at",
            "post_summary",
        ]
        read_only_fields = ["id", "post_id", "updated_at", "created_at", "post_summary"]

    def get_post_summary(self, obj) -> dict:
        post = obj.post
        extracted = post.extracted if isinstance(post.extracted, dict) else {}
        deadline = post.deadline.isoformat() if post.deadline else extracted.get("deadline")
        return {
            "id": str(post.id),
            "company": extracted.get("company"),
            "role": extracted.get("role"),
            "deadline": deadline,
            "verdict": post.verdict,
            "score": post.score,
        }

