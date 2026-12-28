"""FA-YOLOCR inference: detect -> crop -> three recognizers -> fuzzy fusion -> title."""
import json
import time
from pathlib import Path

from .fusion import rank_calibrator, select
from .geometry import bbox, crop, quality, title_indices

DATA_DIR = Path(__file__).resolve().parent / "data"
MIN_REGION_SIDE = 4


class OcrPipeline:
    def __init__(self, detector, recognizers, calibration=None):
        self.detector = detector
        self.recognizers = recognizers
        self.model_names = [model.name for model in recognizers]
        self.calibrate = rank_calibrator(calibration) if calibration else None

    @classmethod
    def load(cls, detector, device, model_dir, yolo_weights=""):
        from .adapters import get_detector, get_recognizers

        calibration = json.loads(
            (DATA_DIR / f"confidence_rank_{detector}.json").read_text(encoding="utf-8"))
        return cls(get_detector(detector, yolo_weights, device),
                   get_recognizers(device, model_dir), calibration)

    def recognize(self, image):
        started = time.perf_counter()
        polygons = self.detector.detect(image)
        detection_ms = (time.perf_counter() - started) * 1000

        kept = []
        for polygon in polygons:
            box = bbox(polygon)
            if box[2] - box[0] >= MIN_REGION_SIDE and box[3] - box[1] >= MIN_REGION_SIDE:
                kept.append((polygon, box))
        title_ids = title_indices([box for _, box in kept])

        regions = []
        for index, (polygon, box) in enumerate(kept):
            region_image = crop(image, polygon)
            region_quality = quality(region_image)
            candidates = [model.recognize(region_image) for model in self.recognizers]
            selected, scores = select(candidates, region_quality, "fuzzy", self.calibrate)
            has_text = bool(selected.text.strip())
            regions.append({
                "id": index,
                "bbox": box,
                "polygon": polygon,
                "quality": region_quality,
                "is_title": index in title_ids,
                "text": selected.text,
                "selected_model": selected.model if has_text else None,
                "fusion_score": scores[selected.model] if has_text else None,
                "candidates": [
                    {"model": c.model, "text": c.text, "confidence": c.confidence} for c in candidates
                ],
            })

        ordered = sorted(regions, key=lambda row: (row["bbox"][1], row["bbox"][0]))
        return {
            "detector": self.detector.name,
            "image": {"width": image.width, "height": image.height},
            "title_estimate": " ".join(regions[index]["text"] for index in title_ids).strip(),
            "text": "\n".join(row["text"] for row in ordered if row["text"].strip()),
            "fusion": {
                "method": "fuzzy",
                "confidence_source": "validation_rank" if self.calibrate else "raw",
            },
            "models": self._per_model(ordered),
            "regions": ordered,
            "timing_ms": {
                "detection": round(detection_ms, 2),
                "total": round((time.perf_counter() - started) * 1000, 2),
            },
        }

    def _per_model(self, regions):
        lines = {name: [] for name in self.model_names}
        for region in regions:
            for candidate in region["candidates"]:
                if candidate["text"].strip():
                    lines[candidate["model"]].append(candidate)
        return [{
            "model": name,
            "text": "\n".join(row["text"] for row in rows),
            "mean_confidence": sum(row["confidence"] for row in rows) / len(rows) if rows else None,
        } for name, rows in lines.items()]
