#!/bin/bash
# Draws the screens without a device: tools/preview.sh <folder for the pictures>
# (the previews are in app/src/debug/.../ui/Previews.kt; needs the Android CLI, `android`)
set -e
cd "$(dirname "$0")/.."
out="${1:?where to put the pictures}"; mkdir -p "$out"
P=com.jeiel85.alkkagi.ui.PreviewsKt
android preview render --output "$(cygpath -w "$out" 2>/dev/null || echo "$out")" \
  --fqn $P.Start --fqn $P.Aiming --fqn $P.Theirs --fqn $P.Flying --fqn $P.Won --fqn $P.Lost --fqn $P.Rules --fqn $P.New --fqn $P.Wide --fqn $P.Small :app
