from unittest import TestCase

from ocr.fusion import Candidate, memberships, normalize, rank_calibrator, select
from ocr.geometry import title_indices


class FusionTests(TestCase):
    def test_normalize_keeps_vietnamese_accents(self):
        self.assertEqual(normalize("ĐẤT RỪNG – Phương Nam!"), "đất rừng phương nam")
        self.assertNotEqual(normalize("Đất"), normalize("Dat"))

    def test_agreement_beats_a_single_confident_model(self):
        candidates = [Candidate("vietocr", "Đất Rừng Phương Nam", .92),
                      Candidate("paddleocr", "Đất Rừng Phương Nam", .87),
                      Candidate("easyocr", "Dat Rung Phuong Narn", .95)]
        self.assertEqual(select(candidates, .5)[0].text, "Đất Rừng Phương Nam")
        self.assertEqual(select(candidates, .5, "confidence")[0].model, "easyocr")

    def test_poor_crops_rely_on_agreement(self):
        candidates = [Candidate("a", "một hai", .55), Candidate("b", "một hai", .55), Candidate("c", "xyz", 1.)]
        self.assertEqual(select(candidates, 0.)[0].text, "một hai")
        self.assertEqual(select(candidates, 1.)[0].text, "xyz")

    def test_empty_text_is_never_preferred(self):
        self.assertEqual(select([], 1)[0].text, "")
        self.assertEqual(select([Candidate("a", "", .99), Candidate("b", "a", .2)], .5)[0].text, "a")

    def test_memberships_and_rank_calibration(self):
        for step in range(101):
            self.assertAlmostEqual(sum(memberships(step / 100)), 1)
        self.assertAlmostEqual(rank_calibrator({"a": [.1, .2, .3, .4, .5]})("a", .3), .5)

    def test_title_region_groups_large_neighbouring_lines(self):
        self.assertEqual(title_indices([]), [])
        boxes = [[10, 10, 80, 20], [20, 30, 90, 58], [20, 60, 90, 90]]
        self.assertEqual(set(title_indices(boxes)), {1, 2})
