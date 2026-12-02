"""
Asynchronous FCM push notifications when a placement drive becomes Officially Verified.
"""

import logging
import threading
from typing import Iterable, List, Tuple

from django.conf import settings
from django.contrib.auth import get_user_model
from django.db import transaction

from apps.core.authentication import init_firebase_admin
from apps.posts.models import Post

logger = logging.getLogger(__name__)
User = get_user_model()

MAX_FCM_BATCH_SIZE = 500

BRANCH_ALIAS_GROUPS = [
    {"CSE", "CS", "COMPUTER SCIENCE", "COMPUTER SCIENCE AND ENGINEERING", "COMPUTER SCIENCE & ENGINEERING"},
    {"IT", "INFORMATION TECHNOLOGY"},
    {"ECE", "ELECTRONICS", "ELECTRONICS AND COMMUNICATION", "ELECTRONICS & COMMUNICATION"},
    {"EE", "EEE", "ELECTRICAL", "ELECTRICAL ENGINEERING", "ELECTRICAL AND ELECTRONICS"},
    {"ME", "MECH", "MECHANICAL", "MECHANICAL ENGINEERING"},
    {"CE", "CIVIL", "CIVIL ENGINEERING"},
    {"CHE", "CHEMICAL", "CHEMICAL ENGINEERING"},
    {"AIDS", "AIML", "AI", "ML", "DATA SCIENCE", "ARTIFICIAL INTELLIGENCE"},
]


def _branch_matches(user_branch: str, allowed_branches: list) -> bool:
    user_b = str(user_branch).upper().strip()
    if not user_b:
        return False

    user_tokens = {user_b}
    for group in BRANCH_ALIAS_GROUPS:
        if any(alias in user_b or user_b in alias for alias in group):
            user_tokens.update(group)

    for allowed in allowed_branches:
        allowed_u = str(allowed).upper().strip()
        if not allowed_u:
            continue
        if any(tok in allowed_u or allowed_u in tok for tok in user_tokens):
            return True
    return False


def user_matches_drive(user, extracted: dict) -> bool:
    """
    Determine whether a student's profile satisfies the verified drive's eligibility.
    Missing eligibility criteria on the drive are treated as open to everyone.
    """
    if not isinstance(extracted, dict):
        return True

    elig = extracted.get("eligibility")
    if not elig or not isinstance(elig, dict):
        return True

    # 1. CGPA requirement
    min_cgpa = elig.get("min_cgpa")
    if min_cgpa is not None:
        if user.cgpa is None:
            return False
        try:
            if float(user.cgpa) < float(min_cgpa):
                return False
        except (TypeError, ValueError):
            return False

    # 2. Graduating batch requirement
    batches = elig.get("batches")
    if batches:
        if user.batch is None or user.batch not in batches:
            return False

    # 3. Allowed branch requirement
    branches = elig.get("branches")
    if branches:
        if not _branch_matches(user.branch or "", branches):
            return False

    return True


def get_matching_recipient_users(post: Post, moderator_id) -> List:
    """
    Return all opted-in users with a non-empty FCM token whose profile matches
    the drive eligibility, excluding the verifying moderator.
    """
    candidates = (
        User.objects.filter(notify_new_drives=True)
        .exclude(fcm_token="")
        .exclude(fcm_token__isnull=True)
    )
    if moderator_id is not None:
        candidates = candidates.exclude(id=moderator_id)

    extracted = post.extracted if isinstance(post.extracted, dict) else {}
    return [user for user in candidates if user_matches_drive(user, extracted)]


def build_verified_drive_payload(post: Post) -> Tuple[str, str, dict]:
    extracted = post.extracted if isinstance(post.extracted, dict) else {}
    company = (extracted.get("company") or "").strip() or "Campus"
    role = (extracted.get("role") or "").strip() or "Placement Drive"
    ctc = (extracted.get("ctc_or_stipend") or "").strip()
    deadline = post.deadline.strftime("%Y-%m-%d") if post.deadline else (extracted.get("deadline") or "")

    title = f"{company} drive verified"
    body_parts = [role]
    if ctc:
        body_parts.append(ctc)
    if deadline:
        body_parts.append(f"Deadline: {deadline}")
    body = " · ".join(body_parts)

    data = {
        "post_id": str(post.id),
        "type": "verified_drive",
        "title": title,
        "body": body,
    }
    return title, body, data


def _chunked(items: List, size: int) -> Iterable[List]:
    for i in range(0, len(items), size):
        yield items[i : i + size]


def send_verified_drive_notifications(post_id, moderator_id=None) -> None:
    """
    Fetch verified post + matching opted-in recipients and dispatch FCM multicast
    batches (max 500 tokens per call). Safe against any error.
    """
    try:
        post = Post.objects.filter(id=post_id).first()
        if post is None:
            logger.warning("Verified drive notification skipped: post %s not found.", post_id)
            return

        recipients = get_matching_recipient_users(post, moderator_id)
        if not recipients:
            logger.info("No matching opted-in recipients for verified post %s.", post_id)
            return

        title, body, data = build_verified_drive_payload(post)
        tokens = [u.fcm_token for u in recipients if u.fcm_token]
        if not tokens:
            return

        if getattr(settings, "FIREBASE_AUTH_MOCK", False):
            logger.info(
                "[MOCK FCM] Would send verified-drive alert '%s' (%s) for post %s to %d user(s).",
                title,
                body,
                post_id,
                len(tokens),
            )
            return

        init_firebase_admin()
        from firebase_admin import messaging

        invalid_tokens: List[str] = []
        for batch_tokens in _chunked(tokens, MAX_FCM_BATCH_SIZE):
            message = messaging.MulticastMessage(
                notification=messaging.Notification(title=title, body=body),
                data=data,
                tokens=batch_tokens,
            )
            batch_response = messaging.send_each_for_multicast(message)
            for idx, resp in enumerate(getattr(batch_response, "responses", [])):
                if not getattr(resp, "success", True):
                    exc = getattr(resp, "exception", None)
                    err_code = getattr(exc, "code", "") or ""
                    exc_name = type(exc).__name__ if exc else ""
                    if (
                        "Unregistered" in exc_name
                        or "InvalidArgument" in exc_name
                        or err_code in ("UNREGISTERED", "INVALID_ARGUMENT", "registration-token-not-registered")
                    ):
                        invalid_tokens.append(batch_tokens[idx])
                    else:
                        logger.warning("FCM send failed for a recipient on post %s: %s", post_id, exc)

        if invalid_tokens:
            cleared = User.objects.filter(fcm_token__in=invalid_tokens).update(fcm_token="")
            logger.info("Cleared %d invalid/unregistered FCM token(s).", cleared)

    except Exception as exc:
        logger.exception("Failed dispatching verified-drive FCM notifications for post %s: %s", post_id, exc)


def schedule_verified_drive_notifications(post_id, moderator_id=None) -> None:
    """
    Schedule non-blocking push notification dispatch after the DB transaction commits.
    """
    def _launch_thread():
        thread = threading.Thread(
            target=send_verified_drive_notifications,
            args=(post_id, moderator_id),
            daemon=True,
        )
        thread.start()

    transaction.on_commit(_launch_thread)
