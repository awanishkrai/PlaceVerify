"""
Integration tests for ApplicationTracker endpoints:
- GET /api/v1/me/applications?status=
- PUT /api/v1/posts/{id}/application
- DELETE /api/v1/posts/{id}/application
- Bookmark <-> Saved tracker consistency & user isolation
"""

import pytest
from rest_framework import status
from apps.posts.models import ApplicationTracker, Bookmark, Post


@pytest.mark.django_db
def test_application_create_update_delete_flow(auth_client_student, sample_post):
    # Create tracker entry via PUT
    put_res = auth_client_student.put(
        f"/api/v1/posts/{sample_post.id}/application",
        {"status": "applied", "note": "Submitted resume + portfolio on official portal."},
        format="json",
    )
    assert put_res.status_code == status.HTTP_200_OK
    assert put_res.data["status"] == "applied"
    assert put_res.data["note"] == "Submitted resume + portfolio on official portal."
    assert put_res.data["post_id"] == str(sample_post.id)
    assert put_res.data["post_summary"]["company"] == "Google"
    assert put_res.data["post_summary"]["role"] == "SWE Intern"
    assert put_res.data["post_summary"]["score"] == 95
    assert put_res.data["post_summary"]["verdict"] == "likely_genuine"

    # Update tracker entry via PUT (same user + post updates existing row)
    update_res = auth_client_student.put(
        f"/api/v1/posts/{sample_post.id}/application",
        {"status": "interview", "note": "Round 1 coding test scheduled Friday 4pm."},
        format="json",
    )
    assert update_res.status_code == status.HTTP_200_OK
    assert update_res.data["status"] == "interview"
    assert ApplicationTracker.objects.filter(post=sample_post).count() == 1

    # List all applications
    list_res = auth_client_student.get("/api/v1/me/applications")
    assert list_res.status_code == status.HTTP_200_OK
    assert list_res.data["count"] == 1
    assert list_res.data["results"][0]["status"] == "interview"

    # Delete tracker entry
    del_res = auth_client_student.delete(f"/api/v1/posts/{sample_post.id}/application")
    assert del_res.status_code == status.HTTP_200_OK
    assert not ApplicationTracker.objects.filter(post=sample_post).exists()


@pytest.mark.django_db
def test_application_status_filtering_and_validation(auth_client_student, student_user, sample_post):
    second_post = Post.objects.create(
        submitter=student_user,
        raw_text="Microsoft SWE Full Time 2025 drive.",
        extracted={"company": "Microsoft", "role": "SDE-1", "employment_type": "full_time"},
        score=88,
        verdict="likely_genuine",
        status="pending",
        simhash="fedcba9876543210",
    )

    auth_client_student.put(
        f"/api/v1/posts/{sample_post.id}/application",
        {"status": "saved", "note": ""},
        format="json",
    )
    auth_client_student.put(
        f"/api/v1/posts/{second_post.id}/application",
        {"status": "offer", "note": "Received offer letter!"},
        format="json",
    )

    res_offer = auth_client_student.get("/api/v1/me/applications?status=offer")
    assert res_offer.status_code == status.HTTP_200_OK
    assert res_offer.data["count"] == 1
    assert res_offer.data["results"][0]["post_summary"]["company"] == "Microsoft"

    res_invalid = auth_client_student.get("/api/v1/me/applications?status=invalid_state")
    assert res_invalid.status_code == status.HTTP_400_BAD_REQUEST
    assert res_invalid.data["error"]["code"] == "validation_error"


@pytest.mark.django_db
def test_application_permissions_and_isolation(api_client, auth_client_student, auth_client_mod, sample_post):
    # Unauthenticated requests rejected with 401
    assert api_client.get("/api/v1/me/applications").status_code == status.HTTP_401_UNAUTHORIZED
    assert api_client.put(
        f"/api/v1/posts/{sample_post.id}/application",
        {"status": "saved"},
        format="json",
    ).status_code == status.HTTP_401_UNAUTHORIZED

    # Student creates an entry
    auth_client_student.put(
        f"/api/v1/posts/{sample_post.id}/application",
        {"status": "applied", "note": "Student private note"},
        format="json",
    )

    # Moderator (different user) cannot see student's application entries
    mod_list = auth_client_mod.get("/api/v1/me/applications")
    assert mod_list.status_code == status.HTTP_200_OK
    assert mod_list.data["count"] == 0

    # Moderator deleting own non-existent entry does NOT delete student's entry
    auth_client_mod.delete(f"/api/v1/posts/{sample_post.id}/application")
    assert auth_client_student.get("/api/v1/me/applications").data["count"] == 1


@pytest.mark.django_db
def test_bookmark_creates_and_clears_saved_tracker_entry(auth_client_student, student_user, sample_post):
    # Bookmark creates a Saved entry
    bm_res = auth_client_student.post(f"/api/v1/posts/{sample_post.id}/bookmark")
    assert bm_res.status_code == status.HTTP_200_OK
    assert bm_res.data["is_bookmarked"] is True

    entry = ApplicationTracker.objects.get(user=student_user, post=sample_post)
    assert entry.status == "saved"

    # Unbookmark deletes tracker entry
    unbm_res = auth_client_student.delete(f"/api/v1/posts/{sample_post.id}/bookmark")
    assert unbm_res.status_code == status.HTTP_200_OK
    assert unbm_res.data["is_bookmarked"] is False
    assert not ApplicationTracker.objects.filter(user=student_user, post=sample_post).exists()
    assert not Bookmark.objects.filter(user=student_user, post=sample_post).exists()
