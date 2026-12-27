"""Small regression checks for the deterministic cover press."""
import unittest

from generate_covers import GENRES, OUT, art


class CoverPressTest(unittest.TestCase):
    def test_all_slugs_are_unique_and_repeatable(self):
        self.assertEqual(16, len(GENRES))
        self.assertEqual(16, len(set(GENRES)))
        for index, slug in enumerate(GENRES):
            with self.subTest(slug=slug):
                self.assertEqual(art(slug, index).tobytes(), art(slug, index).tobytes())

    def test_every_slug_has_a_budgeted_android_asset(self):
        files = [OUT / f"genre_{slug.replace('-', '_')}.webp" for slug in GENRES]
        self.assertTrue(all(path.is_file() for path in files))
        self.assertTrue(all(path.stat().st_size <= 40 * 1024 for path in files))
        self.assertLess(sum(path.stat().st_size for path in files), 500 * 1024)


if __name__ == "__main__":
    unittest.main()
