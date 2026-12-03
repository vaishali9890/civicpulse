"""Tiny TF-IDF + Logistic Regression complaint classifier.

Replace DATA with real labelled complaints (or a fine-tuned model) as the project grows.
Output is a *recommendation*; the Spring Boot backend never applies it without an admin.
"""
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.pipeline import make_pipeline

DATA = {
    "POTHOLE": [
        "big pothole on the main road", "road is damaged with deep holes", "pothole near the bus stop causing accidents",
        "broken road surface and cracks", "huge crater in the middle of the street", "road full of potholes vehicles damaged",
        "tar road washed away after rain", "bumpy road with many pits",
    ],
    "GARBAGE": [
        "garbage not collected for a week", "overflowing dustbin smells bad", "trash piled up near the market",
        "waste dumped on the roadside", "garbage truck did not come", "rubbish everywhere in our lane",
        "dead animal and waste on the street", "plastic waste burning near houses",
    ],
    "STREETLIGHT": [
        "street light not working at night", "dark road because lamp is broken", "streetlight flickering continuously",
        "no lights on the bridge it is unsafe", "lamp post fell down", "all street lamps are off in our colony",
        "light pole wire hanging with sparks", "public lighting failure near the park",
    ],
    "WATER_LEAK": [
        "water pipe leaking on the road", "drinking water pipeline burst", "tap water wasted from broken main pipe",
        "no water supply since two days", "water leaking from underground pipe", "pipeline leakage flooding the lane",
        "contaminated drinking water supply", "water tank overflow from municipal line",
    ],
    "DRAINAGE": [
        "drain is blocked and overflowing", "sewage water on the road", "open manhole is dangerous",
        "gutter overflow smells terrible", "drainage clogged after rain causing flooding", "sewer line blocked in our street",
        "stagnant dirty water breeding mosquitoes", "storm water drain full of plastic",
    ],
}

HIGH_WORDS = ("accident", "danger", "flood", "overflow", "urgent", "hospital", "school", "child", "spark",
              "live wire", "shock", "injur", "collapse", "open manhole", "burst", "contaminated")
LOW_WORDS = ("minor", "small", "slight", "faded", "cosmetic")

_X, _y = [], []
for label, texts in DATA.items():
    _X += texts
    _y += [label] * len(texts)

_model = make_pipeline(TfidfVectorizer(ngram_range=(1, 2)), LogisticRegression(max_iter=1000, C=10))
_model.fit(_X, _y)


def predict(text: str) -> dict:
    probs = _model.predict_proba([text])[0]
    best = int(probs.argmax())
    category, confidence = _model.classes_[best], float(probs[best])
    if confidence < 0.30:
        category = "OTHER"
    t = text.lower()
    if any(w in t for w in HIGH_WORDS):
        priority = "HIGH"
    elif any(w in t for w in LOW_WORDS):
        priority = "LOW"
    else:
        priority = "MEDIUM"
    return {"category": category, "priority": priority, "confidence": round(confidence, 3)}
