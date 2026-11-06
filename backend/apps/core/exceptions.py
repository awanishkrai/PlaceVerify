"""
Custom exception handler ensuring consistent error responses:
{
    "error": {
        "code": "error_code_string",
        "message": "Human readable message"
    }
}
"""

import logging
from django.core.exceptions import PermissionDenied as DjangoPermissionDenied
from django.http import Http404
from rest_framework.views import exception_handler
from rest_framework.response import Response
from rest_framework import status
from rest_framework.exceptions import (
    APIException,
    AuthenticationFailed,
    NotAuthenticated,
    PermissionDenied,
    NotFound,
    MethodNotAllowed,
    Throttled,
    ValidationError,
)

logger = logging.getLogger(__name__)


def custom_exception_handler(exc, context):
    # Call REST framework's default exception handler first to get standard response
    response = exception_handler(exc, context)

    code = "server_error"
    message = "An unexpected error occurred."
    status_code = status.HTTP_500_INTERNAL_SERVER_ERROR

    if response is not None:
        status_code = response.status_code
        if isinstance(exc, (AuthenticationFailed, NotAuthenticated)):
            code = "authentication_failed"
            message = str(exc.detail) if hasattr(exc, "detail") else "Authentication failed."
        elif isinstance(exc, (PermissionDenied, DjangoPermissionDenied)):
            code = "permission_denied"
            message = str(exc.detail) if hasattr(exc, "detail") else "You do not have permission to perform this action."
        elif isinstance(exc, (NotFound, Http404)):
            code = "not_found"
            message = str(exc.detail) if hasattr(exc, "detail") else "Requested resource was not found."
        elif isinstance(exc, MethodNotAllowed):
            code = "method_not_allowed"
            message = str(exc.detail) if hasattr(exc, "detail") else "Method not allowed."
        elif isinstance(exc, Throttled):
            code = "rate_limit_exceeded"
            wait = exc.wait
            message = f"Request was throttled. Expected available in {wait} seconds." if wait else "Request rate limit exceeded."
        elif isinstance(exc, ValidationError):
            code = "validation_error"
            if isinstance(response.data, dict):
                # Flatten first validation error into single message
                parts = []
                for k, v in response.data.items():
                    val = v[0] if isinstance(v, list) and v else str(v)
                    parts.append(f"{k}: {val}")
                message = "; ".join(parts)
            elif isinstance(response.data, list):
                message = str(response.data[0]) if response.data else "Validation failed."
            else:
                message = str(response.data)
        elif isinstance(exc, APIException):
            code = getattr(exc, "default_code", "api_error")
            message = str(exc.detail) if hasattr(exc, "detail") else "API error."
        else:
            code = "client_error"
            message = str(response.data) if response.data else "Request failed."
    else:
        logger.error(f"Unhandled exception: {exc}", exc_info=True)
        return Response(
            {
                "error": {
                    "code": "internal_error",
                    "message": "An unexpected internal server error occurred.",
                }
            },
            status=status_code,
        )

    return Response(
        {
            "error": {
                "code": code,
                "message": message,
            }
        },
        status=status_code,
    )

