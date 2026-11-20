import threading
import unittest
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

from playwright.sync_api import (
    Browser,
    BrowserContext,
    Page,
    Playwright,
    expect,
    sync_playwright,
)

BUILD = Path(__file__).resolve().parents[1] / "build"


class BrowserTest(unittest.TestCase):
    server: ThreadingHTTPServer
    thread: threading.Thread
    playwright: Playwright
    browser: Browser
    context: BrowserContext
    page: Page

    @classmethod
    def setUpClass(cls) -> None:
        if not (BUILD / "site/index.html").is_file():
            raise RuntimeError("Build the site before running browser tests.")
        # Serve from a subdirectory to match a GitHub project Pages URL.
        cls.server = ThreadingHTTPServer(
            ("127.0.0.1", 0), partial(SimpleHTTPRequestHandler, directory=BUILD)
        )
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.addClassCleanup(cls.server.server_close)
        cls.addClassCleanup(cls.thread.join, 5)
        cls.addClassCleanup(cls.server.shutdown)
        cls.playwright = sync_playwright().start()
        cls.addClassCleanup(cls.playwright.stop)
        cls.browser = cls.playwright.chromium.launch()
        cls.addClassCleanup(cls.browser.close)

    def setUp(self) -> None:
        self.context = self.browser.new_context()
        self.addCleanup(self.context.close)
        self.page = self.context.new_page()
        self.base_url = f"http://127.0.0.1:{self.server.server_port}/site/"

    def test_orbit_matrix_and_csv_download(self) -> None:
        self.page.goto(self.base_url)
        status = self.page.locator("#status")
        expect(status).to_contain_text("50,000 steps", timeout=45_000)
        expect(self.page.locator("#matrix tbody tr")).to_have_count(12)
        expect(self.page.locator("#multipliers tbody tr")).to_have_count(12)
        expect(self.page.locator("#modulus")).not_to_have_text("—")
        canvas = self.page.locator("#plot")
        before = canvas.evaluate("(canvas) => canvas.toDataURL()")
        phase = self.page.get_by_role("slider", name="Orbit phase")
        phase.press("ArrowRight")
        self.assertNotEqual(canvas.evaluate("(canvas) => canvas.toDataURL()"), before)

        samples = self.page.get_by_label("Steps per orbit")
        samples.fill("512")
        self.page.get_by_role("button", name="Calculate").click()
        expect(status).to_contain_text("512 steps")
        preset = self.page.get_by_label("Orbit", exact=True)
        expect(preset.locator("option:disabled")).to_have_count(10)
        preset.select_option("Lagrange2")
        expect(status).to_contain_text("Lagrange2")
        expect(self.page.locator("#matrix tbody tr")).to_have_count(8)
        with self.page.expect_download() as downloaded:
            self.page.get_by_role("button", name="Download matrix CSV").click()
        csv = downloaded.value.path().read_text().splitlines()
        self.assertEqual([len(row.split(",")) for row in csv], [8] * 8)

        self.page.set_viewport_size({"width": 390, "height": 844})
        self.assertTrue(
            self.page.evaluate("document.documentElement.scrollWidth <= innerWidth")
        )

    def test_runtime_failure_shows_retry(self) -> None:
        self.page.route("**/vendor/pyodide.js", lambda route: route.abort())
        self.page.goto(self.base_url)
        expect(self.page.get_by_role("alert")).to_contain_text("Python could not load")
        expect(self.page.get_by_role("button", name="Reload")).to_be_visible()
