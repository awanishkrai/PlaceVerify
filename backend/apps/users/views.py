from rest_framework import generics, status, permissions
from rest_framework.response import Response
from drf_spectacular.utils import extend_schema, OpenApiResponse
from .models import User
from .serializers import UserProfileSerializer, FCMTokenSerializer


class UserProfileView(generics.RetrieveUpdateAPIView):
    """
    Retrieve or update the authenticated user's academic and notification profile.
    """
    serializer_class = UserProfileSerializer
    permission_classes = [permissions.IsAuthenticated]

    def get_object(self):
        return self.request.user

    @extend_schema(
        summary="Get current user profile",
        responses={200: UserProfileSerializer},
    )
    def get(self, request, *args, **kwargs):
        return super().get(request, *args, **kwargs)

    @extend_schema(
        summary="Update student profile (branch, batch, cgpa, skills)",
        responses={200: UserProfileSerializer},
    )
    def put(self, request, *args, **kwargs):
        return super().put(request, *args, **kwargs)

    @extend_schema(
        summary="Partially update student profile",
        responses={200: UserProfileSerializer},
    )
    def patch(self, request, *args, **kwargs):
        return super().patch(request, *args, **kwargs)


class FCMTokenUpdateView(generics.GenericAPIView):
    """
    Register or update the user's Firebase Cloud Messaging device push token.
    """
    serializer_class = FCMTokenSerializer
    permission_classes = [permissions.IsAuthenticated]

    @extend_schema(
        summary="Update FCM push notification device token",
        responses={
            200: OpenApiResponse(description="Token updated successfully"),
            400: OpenApiResponse(description="Invalid token payload"),
        },
    )
    def post(self, request, *args, **kwargs):
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)

        user = request.user
        user.fcm_token = serializer.validated_data["fcm_token"]
        user.save(update_fields=["fcm_token"])

        return Response(
            {"message": "FCM device token updated successfully.", "fcm_token": user.fcm_token},
            status=status.HTTP_200_OK,
        )

