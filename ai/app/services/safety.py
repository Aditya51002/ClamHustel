import json
import re
from pathlib import Path

DATA_DIR = Path(__file__).parent.parent / "data"

with open(DATA_DIR / "crisis_terms.json") as f:
    CRISIS_TERMS = json.load(f)

# Build a regex pattern for whole words
PATTERN = re.compile(r'\b(' + '|'.join(map(re.escape, CRISIS_TERMS)) + r')\b', re.IGNORECASE)

def check_crisis(text: str) -> bool:
    if not text:
        return False
    return bool(PATTERN.search(text))
