from rest_framework import serializers
from .models import User


class UserProfileSerializer(serializers.ModelSerializer):
    class Meta:
        model = User
        fields = [
            "id",
            "firebase_uid",
            "email",
            "branch",
            "batch",
            "cgpa",
            "skills",
            "is_moderator",
            "notify_new_drives",
            "fcm_token",
        ]
        read_only_fields = ["id", "firebase_uid", "email", "is_moderator"]

    def validate_cgpa(self, value):
        if value is not None and not (0.0 <= value <= 10.0):
            raise serializers.ValidationError("CGPA must be between 0.0 and 10.0.")
        return value

    def validate_batch(self, value):
        if value is not None and not (2000 <= value <= 2100):
            raise serializers.ValidationError("Please provide a valid 4-digit graduation year.")
        return value


class FCMTokenSerializer(serializers.Serializer):
    fcm_token = serializers.CharField(max_length=255, required=True, allow_blank=False)

