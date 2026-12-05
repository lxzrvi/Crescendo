#!/usr/bin/env python3
"""Guard launcher geometry and the profile button/menu layout."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[2]
svg = ET.parse(root / "logo/Crescendo_main_icon.svg").getroot()
source_path = svg.find("{http://www.w3.org/2000/svg}path")
if source_path is None:
    raise SystemExit("Original launcher SVG has no mark path")
strings = ET.parse(root / "app/src/main/res/values/strings.xml").getroot()
shared = next((item.text for item in strings if item.get("name") == "launcher_mark_path"), None)
if shared is None or " ".join(shared.split()) != " ".join(source_path.get("d", "").split()):
    raise SystemExit("Launcher path differs from the original logo")
vector = ET.parse(root / "app/src/main/res/drawable/ic_launcher_foreground.xml").getroot()
android = "{http://schemas.android.com/apk/res/android}"
vector_path = next(vector.iter("path"), None)
if vector_path is None or vector_path.get(android + "pathData") != "@string/launcher_mark_path":
    raise SystemExit("Launcher foreground is not using the shared mark")
top_chrome = (root / "app/src/main/java/com/lxzrvi/crescendo/ui/home/TopChrome.kt").read_text()
if "modifier = modifier.clip(CircleShape)" not in top_chrome or "Modifier.requiredSize(48.dp)" not in top_chrome:
    raise SystemExit("Profile header is not a circular 48dp control")
profile = (root / "app/src/main/java/com/lxzrvi/crescendo/ui/home/ProfileMenu.kt").read_text()
if "Modifier.width(224.dp)" not in profile or "RoundedCornerShape(18.dp)" not in profile or "ProfileMenuItem(" not in profile:
    raise SystemExit("Profile actions are not displayed in the boxed options menu")
print("Launcher uses the original mark; profile control and options geometry are valid.")
