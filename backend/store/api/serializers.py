from rest_framework import serializers

from ..models import Author, Book, Category, Publisher, Review


class BookSerializer(serializers.ModelSerializer):
    coverImageUrl = serializers.CharField(source="cover_image_url")
    categoryId = serializers.IntegerField(source="category_id")
    categoryName = serializers.CharField(source="category.name")
    publisherId = serializers.IntegerField(source="publisher_id")
    publisherName = serializers.CharField(source="publisher.name")
    authors = serializers.SerializerMethodField()
    listPrice = serializers.DecimalField(source="list_price", max_digits=12, decimal_places=2)
    publicationDate = serializers.DateField(source="publication_date")
    availableStock = serializers.SerializerMethodField()
    averageRating = serializers.SerializerMethodField()
    reviewCount = serializers.IntegerField(source="review_count")

    class Meta:
        model = Book
        fields = ["id", "title", "subtitle", "isbn", "coverImageUrl", "categoryId", "categoryName",
                  "publisherId", "publisherName", "authors", "listPrice", "publicationDate",
                  "availableStock", "averageRating", "reviewCount"]

    def get_authors(self, book):
        links = sorted(book.bookauthor_set.all(), key=lambda link: link.author_order)
        return [{"id": link.author_id, "name": link.author.full_name} for link in links]

    def get_availableStock(self, book):
        inventory = getattr(book, "bookinventory", None)
        return inventory.available_quantity if inventory else 0

    def get_averageRating(self, book):
        return round(float(book.average_rating or 0), 2)


class BookDetailSerializer(BookSerializer):
    pageCount = serializers.IntegerField(source="page_count")
    weightGrams = serializers.IntegerField(source="weight_grams")

    class Meta(BookSerializer.Meta):
        fields = BookSerializer.Meta.fields + [
            "description", "edition", "language", "format", "pageCount", "weightGrams"]


class ReviewSerializer(serializers.ModelSerializer):
    customerName = serializers.CharField(source="customer.full_name")
    createdAt = serializers.DateTimeField(source="created_at")

    class Meta:
        model = Review
        fields = ["id", "rating", "comment", "customerName", "createdAt"]


class CategorySerializer(serializers.ModelSerializer):
    parentId = serializers.IntegerField(source="parent_id")

    class Meta:
        model = Category
        fields = ["id", "name", "description", "parentId"]


class AuthorSerializer(serializers.ModelSerializer):
    name = serializers.CharField(source="full_name")

    class Meta:
        model = Author
        fields = ["id", "name", "country"]


class PublisherSerializer(serializers.ModelSerializer):
    class Meta:
        model = Publisher
        fields = ["id", "name", "website"]
