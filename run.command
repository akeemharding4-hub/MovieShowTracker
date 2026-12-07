#!/bin/bash
cd "$(dirname "$0")" || exit 1
if ! command -v java >/dev/null 2>&1 || ! command -v javac >/dev/null 2>&1; then
  echo "Java JDK 17 or newer is required. Install a JDK, then try again."
  read -r -p "Press Enter to close..."
  exit 1
fi
javac -encoding UTF-8 MovieShowTracker.java && java MovieShowTracker
if [ $? -ne 0 ]; then read -r -p "Press Enter to close..."; fi
