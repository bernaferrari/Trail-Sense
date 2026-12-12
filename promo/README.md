# Trail Sense promo

[Vertical video](Trail-Sense.mp4) · [Matching cover](Cover.png)

The 24-second film is formatted for mobile feeds at 1080 × 1920 and 30 fps.
The captions carry the story with sound off. The stereo instrumental and sound
effects are synthesized in music.py.

The three Android captures in screens/ come from store-listing/en-US/raw/phone/.
Replace them with same-size 1080 × 2340 PNGs to refresh the UI. The landscapes,
compass, phone frame, typography, and transitions are drawn by film.py using
Skia and the app's Google Sans Flex fonts.

## Render

Run from the repository root with uv and FFmpeg (including libx264) on PATH.

```sh
uv run --python 3.12 --with numpy==2.5.5 --with scipy==1.18.1 promo/music.py
uv run --python 3.12 --with numpy==2.5.5 --with skia-python==144.1 promo/film.py
```

Append `preview` to the second command to generate the cover and six stills
without encoding the movie. The score is only needed for the full render.
