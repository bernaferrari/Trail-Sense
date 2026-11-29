set -e

git remote get-url weblate >/dev/null 2>&1 || git remote add weblate https://hosted.weblate.org/git/trail-sense/trail-sense-android/
git remote update weblate
git merge weblate/main
python3 scripts/sync-compose-strings.py
