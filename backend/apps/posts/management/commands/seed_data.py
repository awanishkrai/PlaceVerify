import json
from datetime import datetime, timezone
from pathlib import Path
from django.core.management.base import BaseCommand
from django.contrib.auth import get_user_model
from apps.posts.models import Post, KnownCompany, Vote, Bookmark
from apps.analyzer.simhash import Simhash

User = get_user_model()


class Command(BaseCommand):
    help = "Seeds database with 40 Indian recruiters, sample users, and 30 realistic placement notices."

    def handle(self, *args, **options):
        self.stdout.write("Starting PlaceVerify database seeding...")

        # 1. Create Default Users (Moderator & Student)
        moderator, _ = User.objects.get_or_create(
            firebase_uid="test-mod-uid",
            defaults={
                "username": "moderator",
                "email": "moderator@placeverify.college",
                "is_moderator": True,
                "is_staff": True,
                "is_superuser": True,
            },
        )
        if not moderator.is_moderator:
            moderator.is_moderator = True
            moderator.is_staff = True
            moderator.save()

        student, _ = User.objects.get_or_create(
            firebase_uid="test-student-uid",
            defaults={
                "username": "student_demo",
                "email": "student@placeverify.college",
                "branch": "Computer Science & Engineering",
                "batch": 2025,
                "cgpa": 8.50,
                "skills": ["Kotlin", "Python", "Jetpack Compose", "Django", "SQL"],
            },
        )
        self.stdout.write(self.style.SUCCESS(f"Seeded users: {moderator.email}, {student.email}"))

        # 2. Seed Known Companies (40 Indian Recruiters)
        data_dir = Path(__file__).resolve().parent.parent.parent.parent / "data"
        companies_path = data_dir / "known_companies.json"

        if companies_path.exists():
            with open(companies_path, "r", encoding="utf-8") as f:
                companies_data = json.load(f)
            company_count = 0
            for item in companies_data:
                KnownCompany.objects.update_or_create(
                    name=item["name"],
                    defaults={
                        "official_domains": item.get("official_domains", []),
                        "aliases": item.get("aliases", []),
                    },
                )
                company_count += 1
            self.stdout.write(self.style.SUCCESS(f"Seeded {company_count} verified Indian corporate recruiters."))
        else:
            self.stdout.write(self.style.WARNING(f"File not found: {companies_path}"))

        # 3. Seed Posts (30 realistic samples: 10 genuine, 10 scams, 10 ambiguous)
        posts_path = data_dir / "seed_posts.json"
        if posts_path.exists():
            with open(posts_path, "r", encoding="utf-8") as f:
                posts_data = json.load(f)

            post_count = 0
            for item in posts_data:
                raw_text = item["raw_text"]
                simhash_hex = Simhash(raw_text).to_hex()

                deadline_dt = None
                deadline_str = item["extracted"].get("deadline")
                if deadline_str:
                    try:
                        deadline_dt = datetime.fromisoformat(deadline_str.replace("Z", "+00:00"))
                        if deadline_dt.tzinfo is None:
                            deadline_dt = deadline_dt.replace(tzinfo=timezone.utc)
                    except Exception:
                        pass

                post, created = Post.objects.get_or_create(
                    raw_text=raw_text,
                    defaults={
                        "submitter": student,
                        "source_type": item.get("source_type", "paste"),
                        "extracted": item["extracted"],
                        "rule_signals": [],
                        "score": item["score"],
                        "verdict": item["verdict"],
                        "reasons": item["reasons"],
                        "advice": item.get("advice", ""),
                        "status": item["status"],
                        "simhash": simhash_hex,
                        "deadline": deadline_dt,
                        "is_ai_fallback": False,
                    },
                )

                if created:
                    # Seed demo votes and bookmarks
                    if item["verdict"] in ("likely_genuine", "officially_verified"):
                        Vote.objects.get_or_create(user=student, post=post, defaults={"type": "confirm"})
                        Bookmark.objects.get_or_create(user=student, post=post)
                    elif item["verdict"] == "likely_scam":
                        Vote.objects.get_or_create(user=student, post=post, defaults={"type": "report"})

                post_count += 1

            self.stdout.write(self.style.SUCCESS(f"Seeded {post_count} sample posts (Genuine, Scam, Ambiguous)."))
        else:
            self.stdout.write(self.style.WARNING(f"File not found: {posts_path}"))

        self.stdout.write(self.style.SUCCESS("Database seeding completed successfully!"))

