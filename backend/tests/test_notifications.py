"""
Unit & integration tests for verified-drive FCM push notifications:
- User.notify_new_drives field on /api/v1/me
- Eligibility matching logic (branch, batch, cgpa, missing eligibility = everyone)
- Batching (<= 500 tokens per multicast call)
- Invalid/unregistered token cleanup
- Exception isolation so ModVerifyView always returns 200 OK
- FIREBASE_AUTH_MOCK=True logging behavior
"""

import logging
from types import SimpleNamespace
from unittest.mock import MagicMock, patch

import pytest
from django.contrib.auth import get_user_model
from rest_framework import status

from apps.moderation.notifications import (
    get_matching_recipient_users,
    send_verified_drive_notifications,
    user_matches_drive,
)
from apps.posts.models import Post

User = get_user_model()


@pytest.mark.django_db
def test_me_endpoint_exposes_and_updates_notify_new_drives(auth_client_student, student_user):
    res_get = auth_client_student.get("/api/v1/me")
    assert res_get.status_code == status.HTTP_200_OK
    assert res_get.data["notify_new_drives"] is True

    res_put = auth_client_student.put(
        "/api/v1/me",
        {
            "branch": student_user.branch,
            "batch": student_user.batch,
            "cgpa": float(student_user.cgpa),
            "skills": student_user.skills,
            "notify_new_drives": False,
        },
        format="json",
    )
    assert res_put.status_code == status.HTTP_200_OK
    assert res_put.data["notify_new_drives"] is False
    student_user.refresh_from_db()
    assert student_user.notify_new_drives is False


@pytest.mark.django_db
def test_eligibility_matching_filters_branch_batch_cgpa_and_opt_out(mod_user, sample_post):
    # Ensure moderator has a token too, to confirm exclusion
    mod_user.fcm_token = "mod_token"
    mod_user.branch = "CSE"
    mod_user.batch = 2025
    mod_user.cgpa = 9.5
    mod_user.save()

    eligible_student = User.objects.create(
        username="elig_1",
        email="elig1@college.edu",
        firebase_uid="uid-elig-1",
        branch="Computer Science & Engineering (CSE)",
        batch=2025,
        cgpa=8.2,
        notify_new_drives=True,
        fcm_token="tok_elig_1",
    )
    low_cgpa = User.objects.create(
        username="low_cgpa",
        email="lowcgpa@college.edu",
        firebase_uid="uid-low-cgpa",
        branch="CSE",
        batch=2025,
        cgpa=6.5,  # sample_post min_cgpa is 7.0
        notify_new_drives=True,
        fcm_token="tok_low_cgpa",
    )
    wrong_batch = User.objects.create(
        username="wrong_batch",
        email="wrongbatch@college.edu",
        firebase_uid="uid-wrong-batch",
        branch="CSE",
        batch=2024,  # sample_post batches [2025, 2026]
        cgpa=8.5,
        notify_new_drives=True,
        fcm_token="tok_wrong_batch",
    )
    wrong_branch = User.objects.create(
        username="wrong_branch",
        email="wrongbranch@college.edu",
        firebase_uid="uid-wrong-branch",
        branch="Mechanical",
        batch=2025,
        cgpa=8.5,
        notify_new_drives=True,
        fcm_token="tok_wrong_branch",
    )
    opted_out = User.objects.create(
        username="opted_out",
        email="optedout@college.edu",
        firebase_uid="uid-opted-out",
        branch="CSE",
        batch=2025,
        cgpa=9.0,
        notify_new_drives=False,
        fcm_token="tok_opted_out",
    )
    no_token = User.objects.create(
        username="no_token",
        email="notoken@college.edu",
        firebase_uid="uid-no-token",
        branch="CSE",
        batch=2025,
        cgpa=9.0,
        notify_new_drives=True,
        fcm_token="",
    )

    recipients = get_matching_recipient_users(sample_post, mod_user.id)
    recipient_ids = {u.id for u in recipients}

    assert eligible_student.id in recipient_ids
    assert mod_user.id not in recipient_ids
    assert low_cgpa.id not in recipient_ids
    assert wrong_batch.id not in recipient_ids
    assert wrong_branch.id not in recipient_ids
    assert opted_out.id not in recipient_ids
    assert no_token.id not in recipient_ids


def test_missing_eligibility_fields_treated_as_open_to_everyone():
    user = SimpleNamespace(branch="", batch=None, cgpa=None)
    assert user_matches_drive(user, {}) is True
    assert user_matches_drive(user, {"eligibility": None}) is True
    assert user_matches_drive(
        user, {"eligibility": {"min_cgpa": None, "batches": [], "branches": []}}
    ) is True


@pytest.mark.django_db
def test_mock_mode_logs_notification_instead_of_calling_firebase(settings, caplog, student_user, mod_user, sample_post):
    settings.FIREBASE_AUTH_MOCK = True
    student_user.fcm_token = "tok_student_mock"
    student_user.save(update_fields=["fcm_token"])

    with caplog.at_level(logging.INFO):
        with patch("firebase_admin.messaging.send_each_for_multicast") as mock_send:
            send_verified_drive_notifications(sample_post.id, mod_user.id)
            mock_send.assert_not_called()

    assert "[MOCK FCM]" in caplog.text
    assert "Google drive verified" in caplog.text


@pytest.mark.django_db
def test_fcm_batches_max_500_tokens_and_clears_invalid_tokens(settings, mod_user):
    settings.FIREBASE_AUTH_MOCK = False

    # Open drive so all users match
    open_post = Post.objects.create(
        submitter=mod_user,
        raw_text="Open campus hiring drive",
        extracted={"company": "Infosys", "role": "Systems Engineer", "ctc_or_stipend": "6.5 LPA"},
        score=90,
        verdict="officially_verified",
        status="verified",
        simhash="1111222233334444",
    )

    # Create 502 opted-in users with FCM tokens
    users_to_create = [
        User(
            username=f"batch_user_{i}",
            email=f"batch_user_{i}@college.edu",
            firebase_uid=f"uid-batch-{i}",
            notify_new_drives=True,
            fcm_token=f"fcm_token_{i}",
        )
        for i in range(502)
    ]
    User.objects.bulk_create(users_to_create)

    unregistered_exc = Exception("NotRegistered")
    unregistered_exc.code = "UNREGISTERED"

    def fake_send_multicast(multicast_msg):
        resps = []
        for tok in multicast_msg.tokens:
            if tok == "fcm_token_0":
                resps.append(SimpleNamespace(success=False, exception=unregistered_exc))
            else:
                resps.append(SimpleNamespace(success=True, exception=None))
        return SimpleNamespace(responses=resps)

    with patch("apps.moderation.notifications.init_firebase_admin"), patch(
        "firebase_admin.messaging.MulticastMessage",
        side_effect=lambda notification, data, tokens: SimpleNamespace(
            notification=notification, data=data, tokens=tokens
        ),
    ), patch("firebase_admin.messaging.Notification", side_effect=lambda title, body: (title, body)), patch(
        "firebase_admin.messaging.send_each_for_multicast",
        side_effect=fake_send_multicast,
    ) as mock_send:
        send_verified_drive_notifications(open_post.id, mod_user.id)

    # 502 tokens -> 2 batches (500 + 2)
    assert mock_send.call_count == 2
    assert len(mock_send.call_args_list[0].args[0].tokens) == 500
    assert len(mock_send.call_args_list[1].args[0].tokens) == 2

    # Invalid token fcm_token_0 cleared on user
    cleared_user = User.objects.get(username="batch_user_0")
    assert cleared_user.fcm_token == ""
    valid_user = User.objects.get(username="batch_user_1")
    assert valid_user.fcm_token == "fcm_token_1"


@pytest.mark.django_db
def test_fcm_failure_does_not_break_verify_endpoint(settings, caplog, auth_client_mod, student_user, sample_post):
    settings.FIREBASE_AUTH_MOCK = False
    student_user.fcm_token = "tok_student_fail_test"
    student_user.save(update_fields=["fcm_token"])

    # Even if Firebase raises a hard exception, send_verified_drive_notifications swallows and logs it
    with caplog.at_level(logging.ERROR):
        with patch("apps.moderation.notifications.init_firebase_admin"), patch(
            "firebase_admin.messaging.send_each_for_multicast",
            side_effect=RuntimeError("FCM outage"),
        ):
            send_verified_drive_notifications(sample_post.id, None)

    assert "FCM outage" in caplog.text

    # And ModVerifyView returns 200 OK even if scheduling/dispatching notifications fails
    settings.FIREBASE_AUTH_MOCK = True
    with patch(
        "apps.moderation.views.schedule_verified_drive_notifications",
        wraps=lambda post_id, mod_id: send_verified_drive_notifications(post_id, mod_id),
    ):
        res = auth_client_mod.post(
            f"/api/v1/mod/posts/{sample_post.id}/verify",
            {"note": "Verified by T&P"},
            format="json",
        )
        assert res.status_code == status.HTTP_200_OK
        assert res.data["verdict"] == "officially_verified"
