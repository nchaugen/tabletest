"""Guard release selection, including milestones, release candidates and reruns."""

import io
import unittest
from contextlib import redirect_stderr
from unittest.mock import patch
from urllib.error import HTTPError, URLError

from junit_releases import CACHE_PREFIX, METADATA_URLS, RETRY_DELAYS, fetch_metadata, select_versions

CENTRAL, MIRROR = METADATA_URLS


class MetadataFetchTest(unittest.TestCase):
    def fetch_with(self, *answers):
        """Fetch while the servers give these answers. Keep the addresses asked and the seconds waited."""
        self.asked, self.waited = [], []
        remaining = iter(answers)

        def answer(url, timeout):
            self.asked.append(url)
            response = next(remaining)
            if isinstance(response, Exception):
                raise response
            return io.BytesIO(response)

        with patch("junit_releases.urllib.request.urlopen", answer), \
                patch("junit_releases.time.sleep", self.waited.append), redirect_stderr(io.StringIO()):
            return fetch_metadata()

    def test_asks_only_maven_central_when_it_answers(self):
        self.assertEqual(self.fetch_with(b"central"), b"central")
        self.assertEqual(self.asked, [CENTRAL])

    def test_asks_the_mirror_at_once_when_maven_central_fails(self):
        for failure in (refusal(429), refusal(503), URLError("reset"), TimeoutError()):
            with self.subTest(failure=failure):
                self.assertEqual(self.fetch_with(failure, b"mirror"), b"mirror")
                self.assertEqual(self.asked, [CENTRAL, MIRROR])
                self.assertEqual(self.waited, [])

    def test_waits_and_asks_again_when_both_fail(self):
        self.assertEqual(self.fetch_with(refusal(429), refusal(503), b"central"), b"central")
        self.assertEqual(self.asked, [CENTRAL, MIRROR, CENTRAL])
        self.assertEqual(self.waited, [RETRY_DELAYS[0]])

    def test_fails_when_both_keep_failing(self):
        with self.assertRaises(HTTPError):
            self.fetch_with(*[refusal(429)] * 2 * (len(RETRY_DELAYS) + 1))
        self.assertEqual(self.waited, list(RETRY_DELAYS))


class ReleaseSelectionTest(unittest.TestCase):
    def test_orders_prereleases_before_the_final_release(self):
        versions = ["6.2.0", "6.2.0-RC2", "6.2.0-M10", "6.2.0-RC1", "6.2.0-M2"]
        self.assertEqual(
            select_versions(versions, "6.1.3"),
            ["6.2.0-M2", "6.2.0-M10", "6.2.0-RC1", "6.2.0-RC2", "6.2.0"],
        )

    def test_keeps_all_unseen_new_releases_across_minor_and_major_lines(self):
        self.assertEqual(
            select_versions(["6.1.4", "6.2.0-M1", "7.0.0-M1", "6.1.4"], "6.1.3"),
            ["6.1.4", "6.2.0-M1", "7.0.0-M1"],
        )

    def test_ignores_old_unsupported_and_successfully_tested_versions(self):
        self.assertEqual(
            select_versions(
                ["5.14.0", "6.1.2", "6.1.3", "6.2.0-SNAPSHOT", "6.2.0-beta1", "6.2.0-M1", "6.2.0-M2"],
                "6.1.3", {CACHE_PREFIX + "6.2.0-M1"},
            ),
            ["6.2.0-M2"],
        )

    def test_manual_run_retests_a_known_version_even_at_the_baseline(self):
        self.assertEqual(
            select_versions([], "6.1.3", {CACHE_PREFIX + "6.1.3"}, requested="6.1.3"),
            ["6.1.3"],
        )

    def test_rejects_invalid_manual_versions(self):
        for version in ["6.2.0-SNAPSHOT", "6.2.0-M0", "6.2.0; echo injected", "../6.2.0"]:
            with self.subTest(version=version), self.assertRaises(ValueError):
                select_versions([], "6.1.3", requested=version)

    def test_rejects_older_major_versions_for_this_test_suite(self):
        with self.assertRaises(ValueError):
            select_versions([], "6.1.3", requested="5.12.0")

    def test_final_release_is_newer_than_its_milestone_baseline(self):
        self.assertEqual(select_versions(["6.2.0-M1", "6.2.0"], "6.2.0-M1"), ["6.2.0"])


def refusal(status):
    return HTTPError(CENTRAL, status, "refused", None, None)


if __name__ == "__main__":
    unittest.main()
