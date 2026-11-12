import django_filters
from django.db.models import Q
from .models import Post


class PostFilter(django_filters.FilterSet):
    verdict = django_filters.CharFilter(method="filter_verdict")
    status = django_filters.CharFilter(field_name="status", lookup_expr="iexact")
    branch = django_filters.CharFilter(method="filter_branch")
    batch = django_filters.NumberFilter(method="filter_batch")
    min_cgpa = django_filters.NumberFilter(method="filter_min_cgpa")
    type = django_filters.CharFilter(method="filter_type")
    bookmarked = django_filters.BooleanFilter(method="filter_bookmarked")
    q = django_filters.CharFilter(method="filter_search")

    class Meta:
        model = Post
        fields = ["verdict", "status", "branch", "batch", "min_cgpa", "type", "bookmarked", "q"]

    def filter_verdict(self, queryset, name, value):
        if not value:
            return queryset
        verdicts = [v.strip().lower() for v in value.split(",") if v.strip()]
        return queryset.filter(verdict__in=verdicts)

    def filter_branch(self, queryset, name, value):
        if not value:
            return queryset
        # Search in JSON field extracted.eligibility.branches
        return queryset.filter(
            Q(extracted__eligibility__branches__icontains=value)
            | Q(extracted__eligibility__branches__isnull=True)
        )

    def filter_batch(self, queryset, name, value):
        if not value:
            return queryset
        # JSON contains query or null
        return queryset.filter(
            Q(extracted__eligibility__batches__contains=[int(value)])
            | Q(extracted__eligibility__batches__isnull=True)
        )

    def filter_min_cgpa(self, queryset, name, value):
        if value is None:
            return queryset
        # Posts where min_cgpa is null OR min_cgpa <= student's cgpa
        return queryset.filter(
            Q(extracted__eligibility__min_cgpa__isnull=True)
            | Q(extracted__eligibility__min_cgpa__lte=float(value))
        )

    def filter_type(self, queryset, name, value):
        if not value:
            return queryset
        val = value.lower()
        if val in ("intern", "full_time"):
            return queryset.filter(
                Q(extracted__employment_type=val) | Q(extracted__employment_type="both")
            )
        return queryset.filter(extracted__employment_type=val)

    def filter_bookmarked(self, queryset, name, value):
        request = self.request
        if not request or not request.user.is_authenticated:
            return queryset.none() if value else queryset
        if value:
            return queryset.filter(
                Q(bookmarks__user=request.user) | Q(applications__user=request.user)
            ).distinct()
        return queryset

    def filter_search(self, queryset, name, value):
        if not value:
            return queryset
        return queryset.filter(
            Q(extracted__company__icontains=value)
            | Q(extracted__role__icontains=value)
            | Q(raw_text__icontains=value)
            | Q(extracted__summary__icontains=value)
        )

