import runpy
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET


sync = runpy.run_path(str(Path(__file__).with_name("sync-compose-strings.py")))


class TranslationSyncTest(unittest.TestCase):
    def test_android_quoting_and_spaces(self):
        decode = sync["android_text"]
        self.assertEqual("On\u00a0: OK", decode(" On\u00a0:    OK "))
        self.assertEqual("  A\tB's\n C  ", decode(r'''"  A\tB\'s\n C  "'''))

    def test_regional_array_references_and_plural_fallback(self):
        sources = {
            "values": {
                ("array", "units"): ["@string/unit"],
                ("string", "unit"): "pounds",
                ("plurals", "days"): {"one": "%d day", "other": "%d days"},
            },
            "values-pt": {
                ("string", "unit"): "libras",
                ("plurals", "days"): {"one": "%d dia", "other": "%d dias"},
            },
            "values-pt-rBR": {("string", "another"): "local"},
        }
        outputs = dict(sync["render"]({("array", "units"), ("plurals", "days")}, sources))
        root = ET.fromstring(outputs[sync["COMPOSE"] / "values-pt-rBR" / sync["OUTPUT"]])
        self.assertEqual("libras", root.findtext("string-array[@name='units']/item"))
        self.assertEqual(
            ["days", "one", "%d dia", "days", "other", "%d dias"],
            [item.text for item in root.findall("string-array[@name='shared_plural_forms']/item")],
        )


if __name__ == "__main__":
    unittest.main()
