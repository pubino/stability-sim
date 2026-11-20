import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from typing import Any, ClassVar, cast

import numpy as np

from web.simulation import Preset, analyze, force_jacobians, orbit

ROOT = Path(__file__).resolve().parents[1]


class StabilityTest(unittest.TestCase):
    directory: ClassVar[str]
    presets: ClassVar[list[dict[str, Any]]]

    @classmethod
    def setUpClass(cls) -> None:
        directory = tempfile.TemporaryDirectory()
        cls.addClassCleanup(directory.cleanup)
        cls.directory = directory.name
        subprocess.run(
            [
                "javac",
                "--release",
                "25",
                "-d",
                cls.directory,
                *sorted((ROOT / "astro/galaxy").glob("*.java")),
                *sorted((ROOT / "myutil").glob("*.java")),
                ROOT / "scripts/OrbitReference.java",
            ],
            check=True,
            timeout=60,
        )
        cls.presets = cls.java("catalog")

    @classmethod
    def java(cls, *args: str) -> Any:
        output = subprocess.check_output(
            [
                "java",
                "--add-opens",
                "java.base/java.lang=ALL-UNNAMED",
                "-Djava.awt.headless=true",
                "-cp",
                cls.directory,
                "astro.galaxy.OrbitReference",
                *args,
            ],
            text=True,
            timeout=45,
        )
        return json.loads(output.splitlines()[-1])

    def compare(self, preset: dict[str, Any], samples: int) -> None:
        ref = self.java("trace", preset["name"], str(samples))
        result = json.loads(analyze(json.dumps(preset), samples))
        original = np.array(ref["paths"]).transpose(2, 1, 0)
        paths = orbit(cast(Preset, preset), samples)
        np.testing.assert_allclose(paths, original, atol=2e-13, rtol=2e-13)
        np.testing.assert_allclose(
            np.array(result["paths"]).transpose(1, 0, 2),
            original[np.array(result["indices"]) % samples],
            atol=2e-13,
            rtol=2e-13,
        )
        xx, xv, vx, vv = np.asarray(ref["blocks"])
        actual = np.array(result["matrix"])
        np.testing.assert_allclose(
            actual, np.block([[xx, xv], [vx, vv]]), rtol=4e-9, atol=2e-10
        )
        self.assertEqual(result["dt"], ref["dt"])
        self.assertEqual(len(result["multipliers"]), len(actual))
        moduli = [row[2] for row in result["multipliers"]]
        self.assertEqual(moduli, sorted(moduli, reverse=True))

    def test_every_runnable_preset_matches_java(self) -> None:
        self.assertEqual(len(self.presets), 31)
        runnable = [item for item in self.presets if "reason" not in item]
        self.assertEqual(len(runnable), 21)
        for preset in runnable:
            with self.subTest(preset=preset["name"]):
                self.compare(preset, 512)

    def test_default_resolution_matches_java(self) -> None:
        preset = next(item for item in self.presets if item["name"] == "FigureEight3")
        self.compare(preset, 50_000)

    def test_deployed_catalog_preserves_menu_and_disables_missing_paths(self) -> None:
        deployed = json.loads((ROOT / "build/site/presets.json").read_text())
        self.assertEqual(deployed, self.presets)
        self.assertIn(
            {"name": "Test2", "reason": "No complete Fourier paths in Java."}, deployed
        )

    def test_force_jacobian_preserves_uniform_translation(self) -> None:
        preset = next(item for item in self.presets if item["name"] == "Lagrange2")
        matrices = force_jacobians(orbit(cast(Preset, preset), 100))
        np.testing.assert_allclose(matrices @ [0.2, -1, 0.2, -1], 0, atol=2e-15)
        with self.assertRaisesRegex(ValueError, "100 to 100,000"):
            analyze(json.dumps(preset), 99)
        with self.assertRaisesRegex(ValueError, "zero-distance"):
            force_jacobians(np.zeros((1, 2, 2)))
