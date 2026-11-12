"""
Integration tests for PlaceVerify DRF Endpoints:
- /api/v1/analyze
- /api/v1/posts, /api/v1/posts/{id}
- /api/v1/posts/{id}/vote, /api/v1/posts/{id}/bookmark
- /api/v1/me, /api/v1/me/fcm-token
- Moderator queue and verification actions
- Consistent error JSON structure verification
"""

import pytest
from rest_framework import status
from apps.posts.models import Bookmark, KnownCompany, Post, Vote


@pytest.mark.django_db
def test_post_analyze_endpoint(auth_client_student, settings, monkeypatch):
    settings.ANTHROPIC_API_KEY = ""
    settings.GEMINI_API_KEY = ""
    monkeypatch.delenv("ANTHROPIC_API_KEY", raising=False)
    monkeypatch.delenv("GEMINI_API_KEY", raising=False)
    payload = {
        "text": (
            "Google India SWE Summer 2025 Internship. "
            "Location: Bangalore. Minimum CGPA: 7.5. Stipend: 1,25,000/month. "
            "Apply at https://careers.google.com/jobs. No fees required."
        ),
        "source_type": "paste",
    }
    response = auth_client_student.post("/api/v1/analyze", payload, format="json")
    assert response.status_code == status.HTTP_201_CREATED
    data = response.data
    assert "id" in data
    assert "score" in data
    assert "verdict" in data
    assert "extracted" in data
    assert "reasons" in data
    assert "rule_signals" in data
    assert data["extracted"]["company"] == "Google"
    assert data["verdict"] == "likely_genuine"


@pytest.mark.django_db
def test_post_feed_list_and_filters(api_client, sample_post):
    response = api_client.get("/api/v1/posts")
    assert response.status_code == status.HTTP_200_OK
    assert "results" in response.data
    assert len(response.data["results"]) >= 1

    # Filter by verdict
    resp_filter = api_client.get("/api/v1/posts?verdict=likely_genuine")
    assert resp_filter.status_code == status.HTTP_200_OK
    assert len(resp_filter.data["results"]) >= 1

    # Search query filter
    resp_search = api_client.get("/api/v1/posts?q=Google")
    assert resp_search.status_code == status.HTTP_200_OK
    assert len(resp_search.data["results"]) >= 1


@pytest.mark.django_db
def test_post_detail_endpoint(api_client, sample_post):
    response = api_client.get(f"/api/v1/posts/{sample_post.id}")
    assert response.status_code == status.HTTP_200_OK
    data = response.data
    assert data["id"] == str(sample_post.id)
    assert "raw_text" in data
    assert "rule_signals" in data
    assert "simhash" in data


@pytest.mark.django_db
def test_post_vote_endpoint(auth_client_student, sample_post):
    # Confirm real vote
    res = auth_client_student.post(
        f"/api/v1/posts/{sample_post.id}/vote", {"type": "confirm"}, format="json"
    )
    assert res.status_code == status.HTTP_200_OK
    assert res.data["user_vote"] == "confirm"
    assert res.data["confirm_count"] == 1
    assert res.data["report_count"] == 0

    # Change vote to report scam
    res2 = auth_client_student.post(
        f"/api/v1/posts/{sample_post.id}/vote", {"type": "report"}, format="json"
    )
    assert res2.status_code == status.HTTP_200_OK
    assert res2.data["user_vote"] == "report"
    assert res2.data["confirm_count"] == 0
    assert res2.data["report_count"] == 1

    # Verify post detail serializer exposes user_vote, confirm_count, report_count
    detail_res = auth_client_student.get(f"/api/v1/posts/{sample_post.id}")
    assert detail_res.status_code == status.HTTP_200_OK
    assert detail_res.data["user_vote"] == "report"
    assert detail_res.data["confirm_count"] == 0
    assert detail_res.data["report_count"] == 1


@pytest.mark.django_db
def test_reported_verified_post_appears_in_mod_queue(auth_client_student, auth_client_mod, sample_post):
    # Mark post officially verified first
    sample_post.status = "verified"
    sample_post.verdict = "officially_verified"
    sample_post.save(update_fields=["status", "verdict"])

    # Before any report, verified post should NOT appear in mod queue
    q_before = auth_client_mod.get("/api/v1/mod/queue")
    assert q_before.status_code == status.HTTP_200_OK
    before_ids = [item["id"] for item in q_before.data["results"]]
    assert str(sample_post.id) not in before_ids

    # Student reports the post as a scam
    vote_res = auth_client_student.post(
        f"/api/v1/posts/{sample_post.id}/vote", {"type": "report"}, format="json"
    )
    assert vote_res.status_code == status.HTTP_200_OK
    assert vote_res.data["report_count"] == 1

    # Now the post must appear in mod queue with report_count >= 1
    q_after = auth_client_mod.get("/api/v1/mod/queue")
    assert q_after.status_code == status.HTTP_200_OK
    matching = [item for item in q_after.data["results"] if item["id"] == str(sample_post.id)]
    assert len(matching) == 1
    assert matching[0]["report_count"] == 1
    assert "confirm_count" in matching[0]


@pytest.mark.django_db
def test_post_bookmark_endpoints(auth_client_student, sample_post):
    # Add bookmark
    add_res = auth_client_student.post(f"/api/v1/posts/{sample_post.id}/bookmark")
    assert add_res.status_code == status.HTTP_200_OK
    assert add_res.data["is_bookmarked"] is True

    # Delete bookmark
    del_res = auth_client_student.delete(f"/api/v1/posts/{sample_post.id}/bookmark")
    assert del_res.status_code == status.HTTP_200_OK
    assert del_res.data["is_bookmarked"] is False


@pytest.mark.django_db
def test_user_profile_get_and_update(auth_client_student, student_user):
    # Get profile
    get_res = auth_client_student.get("/api/v1/me")
    assert get_res.status_code == status.HTTP_200_OK
    assert get_res.data["email"] == student_user.email
    assert float(get_res.data["cgpa"]) == 8.5

    # Update profile
    update_res = auth_client_student.put(
        "/api/v1/me",
        {
            "branch": "Information Technology",
            "batch": 2026,
            "cgpa": 9.15,
            "skills": ["Android", "Kotlin", "Compose"],
        },
        format="json",
    )
    assert update_res.status_code == status.HTTP_200_OK
    assert update_res.data["branch"] == "Information Technology"
    assert update_res.data["batch"] == 2026
    assert float(update_res.data["cgpa"]) == 9.15


@pytest.mark.django_db
def test_fcm_token_update(auth_client_student):
    res = auth_client_student.post(
        "/api/v1/me/fcm-token",
        {"fcm_token": "fcm_test_device_token_xyz_123"},
        format="json",
    )
    assert res.status_code == status.HTTP_200_OK
    assert res.data["fcm_token"] == "fcm_test_device_token_xyz_123"


@pytest.mark.django_db
def test_moderator_queue_permissions(auth_client_student, auth_client_mod):
    # Student should receive 403 Forbidden
    res_student = auth_client_student.get("/api/v1/mod/queue")
    assert res_student.status_code == status.HTTP_403_FORBIDDEN
    assert "error" in res_student.data
    assert res_student.data["error"]["code"] == "permission_denied"

    # Moderator should receive 200 OK
    res_mod = auth_client_mod.get("/api/v1/mod/queue")
    assert res_mod.status_code == status.HTTP_200_OK


@pytest.mark.django_db
def test_moderator_actions(auth_client_mod, sample_post):
    # Officially verify post
    verify_res = auth_client_mod.post(
        f"/api/v1/mod/posts/{sample_post.id}/verify",
        {"note": "Approved after university T&P desk confirmation with HR."},
        format="json",
    )
    assert verify_res.status_code == status.HTTP_200_OK
    assert verify_res.data["verdict"] == "officially_verified"
    assert verify_res.data["score"] == 100
    assert verify_res.data["status"] == "verified"

    # Mark as scam
    scam_res = auth_client_mod.post(
        f"/api/v1/mod/posts/{sample_post.id}/scam",
        {"note": "Confirmed spoof campaign."},
        format="json",
    )
    assert scam_res.status_code == status.HTTP_200_OK
    assert scam_res.data["verdict"] == "likely_scam"
    assert scam_res.data["status"] == "scam"


@pytest.mark.django_db
def test_moderator_add_company(auth_client_mod):
    payload = {
        "name": "NVIDIA",
        "official_domains": ["nvidia.com", "careers.nvidia.com"],
        "aliases": ["Nvidia India"],
    }
    res = auth_client_mod.post("/api/v1/mod/companies", payload, format="json")
    assert res.status_code == status.HTTP_201_CREATED
    assert res.data["name"] == "NVIDIA"
    assert KnownCompany.objects.filter(name="NVIDIA").exists()


@pytest.mark.django_db
def test_consistent_error_json_structure(api_client):
    # 404 Not Found error
    res_404 = api_client.get("/api/v1/posts/00000000-0000-0000-0000-000000000000")
    assert res_404.status_code == status.HTTP_404_NOT_FOUND
    assert "error" in res_404.data
    assert "code" in res_404.data["error"]
    assert "message" in res_404.data["error"]
    assert res_404.data["error"]["code"] == "not_found"

    # 401 Unauthorized error on protected action
    res_401 = api_client.post("/api/v1/me/fcm-token", {"fcm_token": "token"})
    assert res_401.status_code == status.HTTP_401_UNAUTHORIZED
    assert "error" in res_401.data
    assert res_401.data["error"]["code"] == "authentication_failed"

