from django.core.management.base import BaseCommand

from ocr.service import load_pipeline


class Command(BaseCommand):
    help = "Download and initialize the pretrained OCR models, so the server can start offline."

    def handle(self, *args, **options):
        pipeline = load_pipeline()
        self.stdout.write(self.style.SUCCESS(
            f"OCR ready: detector={pipeline.detector.name}, recognizers={', '.join(pipeline.model_names)}"))
