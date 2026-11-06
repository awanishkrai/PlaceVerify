"""
WSGI config for PlaceVerify backend.
"""

import os
from django.core.wsgi import get_wsgi_application

os.environ.setdefault("DJANGO_SETTINGS_MODULE", "placeverify.settings")

application = get_wsgi_application()

