from rest_framework import serializers
from apps.posts.models import KnownCompany, ModerationLog


class ModActionSerializer(serializers.Serializer):
    note = serializers.CharField(
        required=False,
        allow_blank=True,
        default="",
        help_text="Reason or placement-cell reference note for this action",
    )


class ModPostUpdateSerializer(serializers.Serializer):
    extracted = serializers.JSONField(required=False, help_text="Updated structured metadata")
    deadline = serializers.DateTimeField(required=False, allow_null=True)
    note = serializers.CharField(required=False, allow_blank=True, default="")


class KnownCompanyCreateSerializer(serializers.ModelSerializer):
    class Meta:
        model = KnownCompany
        fields = ["id", "name", "official_domains", "aliases", "created_at"]
        read_only_fields = ["id", "created_at"]


class ModerationLogSerializer(serializers.ModelSerializer):
    moderator_email = serializers.EmailField(source="moderator.email", read_only=True)
    timestamp = serializers.DateTimeField(source="created_at", read_only=True)
    post_company = serializers.SerializerMethodField()
    post_role = serializers.SerializerMethodField()

    class Meta:
        model = ModerationLog
        fields = [
            "id",
            "moderator_email",
            "post_id",
            "post_company",
            "post_role",
            "action",
            "note",
            "created_at",
            "timestamp",
        ]
        read_only_fields = ["id", "created_at", "timestamp"]

    def get_post_company(self, obj):
        if obj.post and isinstance(obj.post.extracted, dict):
            return obj.post.extracted.get("company")
        return None

    def get_post_role(self, obj):
        if obj.post and isinstance(obj.post.extracted, dict):
            return obj.post.extracted.get("role")
        return None

