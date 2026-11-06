from rest_framework import permissions

class IsModerator(permissions.BasePermission):
    """
    Allows access only to authenticated placement-cell moderators or staff.
    """

    def has_permission(self, request, view):
        return bool(
            request.user
            and request.user.is_authenticated
            and (getattr(request.user, "is_moderator", False) or request.user.is_staff or request.user.is_superuser)
        )


class IsOwnerOrReadOnly(permissions.BasePermission):
    """
    Custom permission to only allow submitter of an object to edit it.
    """

    def has_object_permission(self, request, view, obj):
        if request.method in permissions.SAFE_METHODS:
            return True
        return hasattr(obj, "submitter") and obj.submitter == request.user

