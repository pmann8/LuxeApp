#!/bin/sh
# Copy the pump and grinder recordings (WAV + marks JSON + motion CSV) from the dock phone to tools/dock/audio/.
# shot_*: a timer visit with a Start tap. grind_*: a grind step where the grinder was heard or Next tapped.
# froth_*: a froth step. *.motion.csv: accelerometer, gyroscope, compass, proximity and battery temperature
# logged next to the audio (only while "Save WAV and sensor debug clips" is on); plot with plot_motion.py.
set -e
OUT="$(dirname "$0")/audio"
mkdir -p "$OUT"
n=0
for f in $(adb shell su -c "'ls /data/data/com.luxe.companion/files/audio/'" | tr -d '\r'); do
  adb exec-out su -c "cat /data/data/com.luxe.companion/files/audio/$f" > "$OUT/$f"
  echo "$OUT/$f"
  n=$((n + 1))
done
if [ "$n" -eq 0 ]; then
  echo "No recordings on the phone yet. One is saved each time a shot is timed (shot_*) and each time the grind step hears the grinder or is tapped on (grind_*)."
else
  echo "$n files copied to $OUT"
fi
