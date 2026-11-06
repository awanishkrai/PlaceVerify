"""
Firebase ID Token Authentication for Django REST Framework.
Verifies JWTs issued by Google Firebase Authentication.
Supports local mock authentication for tests and development.
"""

import logging
import os
from django.conf import settings
from django.contrib.auth import get_user_model
from rest_framework import authentication, exceptions

logger = logging.getLogger(__name__)
User = get_user_model()

# Initialize Firebase Admin SDK lazily if configured
_firebase_initialized = False


def init_firebase_admin():
    global _firebase_initialized
    if _firebase_initialized:
        return
    try:
        import firebase_admin
        from firebase_admin import credentials

        if not firebase_admin._apps:
            cred_path = getattr(settings, "FIREBASE_CREDENTIALS_PATH", None)
            if cred_path and os.path.exists(cred_path):
                cred = credentials.Certificate(cred_path)
                firebase_admin.initialize_app(cred)
            else:
                project_id = getattr(settings, "FIREBASE_PROJECT_ID", "placeverify-college-app")
                firebase_admin.initialize_app(options={"projectId": project_id})
        _firebase_initialized = True
    except Exception as e:
        logger.warning(f"Could not initialize Firebase Admin SDK: {e}. Mock auth fallback will be active.")


class FirebaseAuthentication(authentication.BaseAuthentication):
    """
    Authenticate against Firebase ID token passed in Authorization header:
    Authorization: Bearer <firebase_id_token>
    """

    def authenticate_header(self, request):
        return 'Bearer realm="api"'

    def authenticate(self, request):
        auth_header = request.META.get("HTTP_AUTHORIZATION")
        if not auth_header:
            return None

        parts = auth_header.split()
        if len(parts) != 2 or parts[0].lower() != "bearer":
            return None

        id_token = parts[1]

        # 1. Check for mock/dev tokens when enabled
        if getattr(settings, "FIREBASE_AUTH_MOCK", False):
            if id_token.startswith("mock-") or id_token.startswith("test-") or id_token == "dev-token":
                return self._authenticate_mock(id_token)

        # 2. Real Firebase token verification
        init_firebase_admin()
        try:
            import firebase_admin.auth as fb_auth

            decoded_token = fb_auth.verify_id_token(id_token)
            uid = decoded_token.get("uid")
            email = decoded_token.get("email", "")

            if not uid:
                raise exceptions.AuthenticationFailed("Invalid Firebase token: UID missing.")

            user, _ = User.objects.get_or_create(
                firebase_uid=uid,
                defaults={
                    "email": email or f"{uid}@placeverify.college",
                    "username": uid,
                },
            )
            # Update email if provided and changed
            if email and user.email != email:
                user.email = email
                user.save(update_fields=["email"])

            return (user, decoded_token)

        except Exception as e:
            # If Firebase is not reachable or configured in dev mode, handle gracefully
            if getattr(settings, "FIREBASE_AUTH_MOCK", False) and getattr(settings, "DEBUG", False):
                logger.info(f"Firebase token verify failed ({e}), using mock dev user.")
                return self._authenticate_mock(f"mock-{id_token[:16]}")
            logger.error(f"Firebase authentication failed: {e}")
            raise exceptions.AuthenticationFailed(f"Firebase authentication failed: {str(e)}")

    def _authenticate_mock(self, token: str):
        # Format: mock-<uid> or mock-mod-<uid>
        is_mod = "mod" in token
        uid = token.replace(":", "-")
        email = f"{uid}@college.edu"

        user, created = User.objects.get_or_create(
            firebase_uid=uid,
            defaults={
                "username": uid,
                "email": email,
                "is_moderator": is_mod,
                "is_staff": is_mod,
            },
        )
        if is_mod and not user.is_moderator:
            user.is_moderator = True
            user.is_staff = True
            user.save(update_fields=["is_moderator", "is_staff"])

        return (user, {"uid": uid, "email": email, "mock": True})

