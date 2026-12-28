from django import template

register = template.Library()


@register.filter
def grouped(value):
    """1234567.00 -> 1,234,567"""
    return f"{value or 0:,.0f}"


@register.filter
def stars(rating):
    return "★" * rating


@register.simple_tag(takes_context=True)
def page_url(context, number):
    """Link to a page (Paginator number, from 1), keeping the filters. URLs count from 0."""
    query = context["request"].GET.copy()
    query["page"] = number - 1
    return "?" + query.urlencode()


@register.simple_tag
def page_numbers(page):
    return page.paginator.get_elided_page_range(page.number)
