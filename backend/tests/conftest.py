import pytest
from rest_framework.test import APIClient
from django.contrib.auth import get_user_model
from apps.posts.models import Post, KnownCompany

User = get_user_model()


@pytest.fixture
def api_client():
    return APIClient()


@pytest.fixture
def student_user(db):
    user = User.objects.create(
        username="student_tester",
        email="student@college.edu",
        firebase_uid="test-student-uid",
        branch="Computer Science & Engineering",
        batch=2025,
        cgpa=8.50,
        skills=["Python", "Kotlin", "Django"],
        is_moderator=False,
    )
    return user


@pytest.fixture
def mod_user(db):
    user = User.objects.create(
        username="moderator_tester",
        email="mod@college.edu",
        firebase_uid="test-mod-uid",
        branch="Placement Cell",
        is_moderator=True,
        is_staff=True,
    )
    return user


@pytest.fixture
def auth_client_student(student_user):
    client = APIClient()
    client.credentials(HTTP_AUTHORIZATION="Bearer test-student-uid")
    return client


@pytest.fixture
def auth_client_mod(mod_user):
    client = APIClient()
    client.credentials(HTTP_AUTHORIZATION="Bearer mock-mod-test-mod-uid")
    return client


@pytest.fixture
def sample_company(db):
    return KnownCompany.objects.create(
        name="Tata Consultancy Services",
        official_domains=["tcs.com", "nextstep.tcs.com"],
        aliases=["TCS"],
    )


@pytest.fixture
def sample_post(db, student_user):
    return Post.objects.create(
        submitter=student_user,
        raw_text="Google India is hiring SWE Interns 2025 at careers.google.com.",
        source_type="paste",
        extracted={
            "company": "Google",
            "role": "SWE Intern",
            "employment_type": "intern",
            "ctc_or_stipend": "1,25,000/month",
            "location": "Bangalore",
            "eligibility": {"min_cgpa": 7.0, "batches": [2025, 2026], "branches": ["CSE", "IT"]},
            "deadline": "2025-08-30T23:59:59Z",
            "apply_link": "https://careers.google.com/jobs/results/swe-intern",
            "contact_emails": [],
            "contact_phones": [],
            "registration_fee_mentioned": False,
            "summary": "Google India SWE Intern drive",
            "confidence": 0.95,
        },
        rule_signals=[],
        score=95,
        verdict="likely_genuine",
        reasons=["Official career portal verified."],
        advice="Apply before deadline.",
        status="pending",
        simhash="0123456789abcdef",
    )

