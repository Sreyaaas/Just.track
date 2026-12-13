# Note model

Trains the category guesser in `shared/.../domain/NoteModelData.kt`.

- `curated.py`: hand-written everyday items and brands, by kind.
- `*.csv`: names from Wikidata (CC0), capped at 400 per kind and weighted lower.
- Run `python train.py cap=400 ww=0.3` to see accuracy, add `--all` to train on everything and write
  `NoteModelData.kt`, then copy it into `shared/src/commonMain/kotlin/com/justtrack/app/domain/`.
- `NoteKindsTest` checks the app gives the same answers as the trainer: update its numbers after retraining.
