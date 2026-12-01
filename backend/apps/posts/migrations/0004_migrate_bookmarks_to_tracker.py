from django.db import migrations


def migrate_bookmarks_to_tracker(apps, schema_editor):
    Bookmark = apps.get_model("posts", "Bookmark")
    ApplicationTracker = apps.get_model("posts", "ApplicationTracker")
    for bm in Bookmark.objects.all().iterator():
        ApplicationTracker.objects.get_or_create(
            user_id=bm.user_id,
            post_id=bm.post_id,
            defaults={"status": "saved", "note": ""},
        )


def reverse_migrate_bookmarks(apps, schema_editor):
    # Bookmarks remain intact; no destructive reversal required
    pass


class Migration(migrations.Migration):

    dependencies = [
        ("posts", "0003_applicationtracker"),
    ]

    operations = [
        migrations.RunPython(migrate_bookmarks_to_tracker, reverse_migrate_bookmarks),
    ]
